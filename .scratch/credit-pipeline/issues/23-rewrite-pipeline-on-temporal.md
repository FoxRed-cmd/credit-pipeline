# 23: Переписать конвейер на Temporal

**What to build:** `ApplicationWorkflow` ведёт заявку от `submit` до решения
(`APPROVED`/`REJECTED`/`UNDER_REVIEW`). Шаги 04–06 становятся активностями, которые
вызывают текущие use case'ы; синхронные слушатели удалены; `submit` отвечает `202`.
Подпись, таймер 14 дней и выдача — отдельный тикет 07 поверх этого воркфлоу.

**Blocked by:** 21, 22

**Status:** resolved

- [x] `ApplicationWorkflow`: `ID = application-{id}`, старт из outbox,
      `checkDocumentPackage` → `runScoring` → `applyDecision`
- [x] Активности возвращают состояние (`DocumentCheckResult`, `DecisionResult`), а не факт
      выполнения; повтор после коммита не создаёт второй переход
- [x] Сигналы `documentsUploaded`, `officerDecision`; сигнал только будит, состояние
      читается из БД
- [x] Ручные решения в `UNDER_REVIEW`; воркфлоу ждёт сигнала, а не завершается
- [x] Удалить `DocumentPackageListener` и `ScoringCompletedListener`;
      `RunScoringService` и `AutomaticDecisionService` остаются use case'ами
- [x] `POST /submit` → `202 Accepted` + `SUBMITTED`; TypeSpec, сгенерированный клиент,
      `ApplicationLifecycleApiTest` переписан на ожидание
- [x] `TestWorkflowEnvironment` + Mockito + time-skipping: happy path,
      `NEEDS_DOCUMENTS`, `UNDER_REVIEW`
- [x] Smoke на реальном сервере: старт, сигнал, рестарт backend, завершение

## Примечания

- Воркфлоу пока завершается на `APPROVED`/`REJECTED`; ветка подписи, таймер истечения и
  выдача добавляются в 07.
- WebSocket-канал статусов — тикет 08; без него `202` нечем обновить в интерфейсе.

## Комментарии

- 2026-11-14: конвейер переписан, синхронная цепочка удалена.

  **Воркфлоу.** `ApplicationWorkflowImpl` получает заявку из outbox-команды
  `SUBMITTED` (тикет 22) и выполняет `checkDocumentPackage` → `runScoring` →
  `applyDecision`. `DocumentCheckResult` (`COMPLETE`/`NEEDS_DOCUMENTS`),
  `ScoringStepResult` (`CALCULATED`/`ALREADY_CALCULATED`/`NOT_APPLICABLE`) и
  `DecisionResult` (`APPROVED`/`REJECTED`/`UNDER_REVIEW`) лежат в `*.api.model` соседних
  модулей. В `NEEDS_DOCUMENTS` воркфлоу ждёт `documentsUploaded` и проверяет пакет заново;
  в `UNDER_REVIEW` ждёт `officerDecision`. Если специалист запросил документы, следующий
  `documentsUploaded` возвращает процесс к проверке пакета, а не оставляет его в тупике.
  Оба сигнала только поднимают флаг; статус и результат читаются из PostgreSQL.

  **Идемпотентность.** `CheckDocumentPackageService` двигает заявку только из
  `SUBMITTED`/`DOCUMENT_CHECK`, а иначе возвращает текущее состояние.
  `RunScoringService` не создаёт второй `scoring_runs`, если снимок уже записан и после
  него не было нового перехода в `SCORING` (сравнение `updatedAt` заявки с
  `createdAt` последнего расчёта); перезапуск из `UNDER_REVIEW` считается заново.
  `AutomaticDecisionService` при повторе возвращает уже принятое решение и не делает
  второй переход.

  **Границы.** Активности реализует `PipelineActivitiesAdapter` в composition root
  (`app`): модуль `pipeline` по-прежнему видит только `*.api` чужих модулей, а
  `documents-usecase`, `scoring-usecase` и `decision-usecase` не зависят от Temporal.
  `DocumentPackageListener`, `ScoringRequestedListener` и `ScoringCompletedListener`
  удалены; события `ScoringRequestedEvent`/`ScoringCompletedEvent` больше не нужны и
  убраны. Временный `PipelineSmokeController` и `APP_PIPELINE_SMOKE_ENABLED` удалены.

  **Контракт.** `POST /api/v1/applications/{id}/submit` отвечает `202` с карточкой в
  `SUBMITTED`; TypeSpec, `openapi.yaml` и сгенерированные клиенты обновлены.
  `ApplicationLifecycleApiTest` проверяет `202`, `SUBMITTED` и историю из двух записей.
  Остальные API-тесты прогоняют активности вручную (`ApiIntegrationTest.runPipeline`),
  потому что интеграционный контекст поднимается без Temporal.

  **Тесты.** `ApplicationWorkflowTest` — полный пакет, `NEEDS_DOCUMENTS` с сигналом,
  `UNDER_REVIEW` с `officerDecision`, возврат к проверке пакета по `documentsUploaded`,
  повторный старт. `TemporalCommandSenderTest` — доставка сигнала, повторный старт и
  сигнал завершённому процессу. Добавлены unit-тесты идемпотентности
  `CheckDocumentPackageService`, `RunScoringService`, `AutomaticDecisionService`.
  `./scripts/test-backend.sh -B verify` — 110 тестов `app` плюс модульные, ArchUnit и
  Spotless зелёные.

  **Smoke.** `./scripts/temporal-smoke.sh` на поднятом стенде: `submit` → `202`,
  заявка доходит до `NEEDS_DOCUMENTS`, воркфлоу `Running`; после
  `./run.sh restart backend` статус и воркфлоу сохраняются; загрузка документов шлёт
  `documentsUploaded`, заявка уходит в `REJECTED`, воркфлоу `Completed`.
