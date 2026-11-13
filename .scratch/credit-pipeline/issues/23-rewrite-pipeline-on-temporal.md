# 23: Переписать конвейер на Temporal

**What to build:** `ApplicationWorkflow` ведёт заявку от `submit` до решения
(`APPROVED`/`REJECTED`/`UNDER_REVIEW`). Шаги 04–06 становятся активностями, которые
вызывают текущие use case'ы; синхронные слушатели удалены; `submit` отвечает `202`.
Подпись, таймер 14 дней и выдача — отдельный тикет 07 поверх этого воркфлоу.

**Blocked by:** 21, 22

**Status:** ready-for-agent

- [ ] `ApplicationWorkflow`: `ID = application-{id}`, старт из outbox,
      `checkDocumentPackage` → `runScoring` → `applyDecision`
- [ ] Активности возвращают состояние (`DocumentCheckResult`, `DecisionResult`), а не факт
      выполнения; повтор после коммита не создаёт второй переход
- [ ] Сигналы `documentsUploaded`, `officerDecision`; сигнал только будит, состояние
      читается из БД
- [ ] Ручные решения в `UNDER_REVIEW`; воркфлоу ждёт сигнала, а не завершается
- [ ] Удалить `DocumentPackageListener` и `ScoringCompletedListener`;
      `RunScoringService` и `AutomaticDecisionService` остаются use case'ами
- [ ] `POST /submit` → `202 Accepted` + `SUBMITTED`; TypeSpec, сгенерированный клиент,
      `ApplicationLifecycleApiTest` переписан на ожидание
- [ ] `TestWorkflowEnvironment` + Mockito + time-skipping: happy path,
      `NEEDS_DOCUMENTS`, `UNDER_REVIEW`
- [ ] Smoke на реальном сервере: старт, сигнал, рестарт backend, завершение

## Примечания

- Воркфлоу пока завершается на `APPROVED`/`REJECTED`; ветка подписи, таймер истечения и
  выдача добавляются в 07.
- WebSocket-канал статусов — тикет 08; без него `202` нечем обновить в интерфейсе.
