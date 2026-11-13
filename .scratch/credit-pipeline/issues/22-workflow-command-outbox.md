# 22: Outbox команд воркфлоу

**What to build:** команда воркфлоу пишется в `pipeline.workflow_commands` в той же
транзакции, что и смена статуса, а релей доставляет её в Temporal с at-least-once и
повторами. Окна «статус закоммичен, а воркфлоу не запущен» нет.

**Blocked by:** 21

**Status:** ready-for-agent

- [ ] Схема `pipeline` и таблица `workflow_commands` (V10000): `id`, `application_id`,
      `command_type`, `payload`, `status`, `attempts`, `next_attempt_at`, `created_at`,
      `sent_at`, `last_error`
- [ ] Порты `WorkflowCommands` (enqueue) и `CommandSender` (start/signal)
- [ ] Синхронный слушатель внешних событий (`ApplicationSubmittedEvent`,
      `ApplicationSignedEvent`, `ApplicationDeclinedEvent`,
      `OfficerDecisionAppliedEvent`, `ApplicationIssuedManuallyEvent`) → `INSERT` в той же
      транзакции
- [ ] Системные события (`DocumentsRequestedEvent`, `ScoringRequestedEvent`) команд не
      порождают — нет петли «воркфлоу будит сам себя»
- [ ] Релей раз в 1–5 с, `FOR UPDATE SKIP LOCKED`, пачка, backoff, `DEAD`, порядок команд
      одной заявки
- [ ] `signalWithStart` для старта и пробуждения, `REJECT_DUPLICATE`; повторный старт или
      сигнал — no-op
- [ ] Тесты: падение между коммитом и отправкой; дубль команды; `DEAD` после N попыток
- [ ] Просмотр `PENDING`/`DEAD` в админке (можно отложить до 13)
