# 24: Эскалация технического сбоя шага

**What to build:** после исчерпания попыток шага заявка уходит в `UNDER_REVIEW` системным
переходом `ESCALATE`, причина пишется в историю и аудит, воркфлоу ждёт решения офицера.

**Blocked by:** 23

**Status:** resolved

- [x] `ApplicationEvent.ESCALATE` и два перехода в `ApplicationTransitions`:
      `DOCUMENT_CHECK → UNDER_REVIEW`, `SCORING → UNDER_REVIEW`
- [x] Политика ретраев активностей: 5 попыток, экспоненциальный backoff,
      `doNotRetry` для `InvalidStatusTransitionException` и `IllegalArgumentException`
- [x] Активность `escalate` и use case; комментарий истории без стектрейсов и PII
- [x] Воркфлоу ловит `ActivityFailure`, эскалирует и ждёт `officerDecision`
- [x] `OptimisticLockingFailureException` не эскалируется: перечитать и повторить один раз
- [x] Тесты: шаг падает 5 раз → `UNDER_REVIEW`; офицер делает `rerunScoring` → шаг
      повторяется; история и аудит содержат причину
- [x] Сверить код с §3.1 спеки 01 и диаграммой состояний

## Примечания

- Эскалация возвращает исход (`ESCALATED`/`ALREADY_ESCALATED`/`NOT_APPLICABLE`), а не
  бросает исключение, если шаг успел закоммититься до сбоя ответа: иначе неретраибельный
  `InvalidStatusTransitionException` завершал воркфлоу, хотя ADR 0018 §5 требует оставить
  его живым. При `NOT_APPLICABLE` воркфлоу сразу перечитывает состояние.
- Сбой самой активности `escalate` (например, БД недоступна) и сбой
  `approvalDeadline`/`advanceApproval` после подписи не завершают воркфлоу: он ждёт сигнал
  и повторяет шаг. Для выдачи остаётся штатный `issueManually`.
- `diagrams/03-states.puml` синхронизирован с §3.1; PNG не перегенерирован — команды
  PlantUML в репозитории нет.

## Комментарии

- 2026-11-15: эскалация техсбоя реализована.

  **Домен.** `ApplicationEvent.ESCALATE` и два системных перехода из `DOCUMENT_CHECK` и
  `SCORING` в `UNDER_REVIEW` добавлены в `ApplicationTransitions`; матрица переходов
  покрыта тестами.

  **Use case.** Порт `applications.api.port.ApplicationEscalation` и
  `ApplicationEscalationService` пишут системный переход, строку истории и аудит с кодом
  шага (`runScoring`, `checkDocumentPackage`, `applyDecision`), без стектрейсов и PII.
  Повтор после коммита идемпотентен; если статус уже ушёл вперёд, возвращается
  `NOT_APPLICABLE`.

  **Temporal.** Политика ретраев — 5 попыток, экспоненциальный backoff 1 с → ×2 до 30 с,
  `doNotRetry` для `InvalidStatusTransitionException` и `IllegalArgumentException`.
  `ApplicationWorkflowImpl` ловит `ActivityFailure`, вызывает `escalate` и ждёт
  `officerDecision`/`documentsUploaded`; `NOT_APPLICABLE` возвращает цикл к перечитыванию
  состояния. Конфликт версий в адаптере перечитывается и повторяется один раз, поэтому
  гонка с ручным действием не превращается в эскалацию.

  **Тесты.** Workflow: 5 падений шага → `escalate`, процесс `RUNNING`; сигнал офицера
  повторяет шаг; неретраибельный сбой эскалируется с первой попытки; сбой эскалации и
  сбоя выдачи не завершают процесс. API: `ExceptionsQueueApiTest` проверяет статус
  `UNDER_REVIEW`, причину в истории и аудите, идемпотентность повтора и путь
  `escalate → rerunScoring → referToOfficer`. Полный `./scripts/test-backend.sh -B -pl app
  -am test` — BUILD SUCCESS.
