# 22: Outbox команд воркфлоу

**What to build:** команда воркфлоу пишется в `pipeline.workflow_commands` в той же
транзакции, что и смена статуса, а релей доставляет её в Temporal с at-least-once и
повторами. Окна «статус закоммичен, а воркфлоу не запущен» нет.

**Blocked by:** 21

**Status:** resolved

- [x] Схема `pipeline` и таблица `workflow_commands` (V10000): `id`, `application_id`,
      `command_type`, `payload`, `status`, `attempts`, `next_attempt_at`, `created_at`,
      `sent_at`, `last_error`
- [x] Порты `WorkflowCommands` (enqueue) и `CommandSender` (start/signal)
- [x] Синхронный слушатель внешних событий (`ApplicationSubmittedEvent`,
      `ApplicationSignedEvent`, `ApplicationDeclinedEvent`,
      `OfficerDecisionAppliedEvent`, `ApplicationIssuedManuallyEvent`) → `INSERT` в той же
      транзакции
- [x] Системные события (`DocumentsRequestedEvent`, `ScoringRequestedEvent`) команд не
      порождают — нет петли «воркфлоу будит сам себя»
- [x] Релей раз в 1–5 с, `FOR UPDATE SKIP LOCKED`, пачка, backoff, `DEAD`, порядок команд
      одной заявки
- [x] `signalWithStart` для старта и пробуждения, `REJECT_DUPLICATE`; повторный старт или
      сигнал — no-op
- [x] Тесты: падение между коммитом и отправкой; дубль команды; `DEAD` после N попыток
- [ ] Просмотр `PENDING`/`DEAD` в админке (можно отложить до 13)

## Комментарии

- 2026-11-14: outbox команд реализован, админский просмотр отложен до тикета 13.

  **Схема.** `pipeline.workflow_commands` (`V10000__workflow_commands.sql`) хранит
  `SUBMITTED`/`SIGN`/`DECLINE`/`OFFICER_DECISION`/`ISSUE_MANUALLY`, `payload` в `JSONB`
  (снимок для диагностики), статусы `PENDING`/`SENT`/`DEAD`, попытки, `next_attempt_at`,
  `sent_at` и `last_error`. `application_id` — `BIGINT` без cross-schema FK; индексы
  `(status, next_attempt_at, id)` и `(application_id, id)`.

  **Запись.** `pipeline-adapter-event` подписан на внешние события и пишет команду через
  порт `WorkflowCommands` в транзакции издателя: команда и смена статуса коммитятся
  вместе. Метод `enqueue` объявлен с `Propagation.MANDATORY`, поэтому событие вне
  транзакции падает, а не коммитит строку отдельно. `DocumentsRequestedEvent` и
  `ScoringRequestedEvent` не подписаны. Добавлены события `ApplicationSignedEvent`,
  `ApplicationDeclinedEvent`, `ApplicationIssuedManuallyEvent` (`applications-api`) и
  `OfficerDecisionAppliedEvent` (`decision-api`); их публикуют тикеты 07 и 10.

  **Отправка.** `WorkflowCommandDispatcher` раз в 2 секунды забирает пачку через
  `SELECT … FOR UPDATE SKIP LOCKED`, отправляет внутри транзакции и отмечает `SENT`.
  Падение после отправки и до коммита откатывает отметку — команда уходит повторно
  (at-least-once), получатель идемпотентен. Ошибка отправки возвращает `PENDING` с
  экспоненциальным backoff (2 с, 4 с, 8 с, 16 с), после 5 попыток — `DEAD`. Пока
  предыдущая команда заявки не доставлена (`PENDING` или `DEAD`), более поздние не
  выбираются: порядок сохраняется, а `DEAD` ждёт ручного повтора из админки (тикет 13).
  `TemporalCommandSender` использует только `signalWithStart` с `REJECT_DUPLICATE`:
  отсутствующий процесс создаётся, запущенный получает сигнал, повторный старт не
  создаёт второй экземпляр, сигнал завершённому воркфлоу считается доставленным.
  `SUBMITTED` стартует процесс и будит его сигналом `documentsUploaded` после resubmit;
  сам обработчик в текущем воркфлоу пока пустой — повторную проверку пакета добавит
  тикет 23.

  **Тесты.** `WorkflowCommandDispatcherTest` — команда, закоммиченная без отправки,
  доезжает; ошибка отправки даёт backoff; `DEAD` после N попыток; порядок команд
  заявки; успешная отправка без отметки доставляется повторно. `TemporalCommandSenderTest`
  — повторный старт и сигнал завершённому процессу no-op, `signalWithStart` поднимает
  отсутствующий воркфлоу, `documentsUploaded` попадает в историю.
  `WorkflowCommandListenerTest` — маппинг событий в типы команд. `WorkflowOutboxApiTest`
  — после `submit` строка `SUBMITTED/PENDING` существует в БД при выключенном релее;
  откат транзакции не оставляет команду; SQL-запрос пачки не отдаёт более позднюю
  команду ни за `PENDING`, ни за `DEAD` предшественником. Полная сборка —
  `./scripts/test-backend.sh -B verify` (110 тестов `app` плюс модульные).

  **Конфигурация.** `app.pipeline.relay.enabled` (по умолчанию `true`), `interval`
  `2s`, `batch-size` 50, `max-attempts` 5, `initial-backoff` 2s, `max-backoff` 1m;
  Flyway-локация `classpath:db/migration/pipeline`. В интеграционных тестах релей и
  Temporal-воркеры выключены, чтобы контекст не стучался в `localhost:7233`.
