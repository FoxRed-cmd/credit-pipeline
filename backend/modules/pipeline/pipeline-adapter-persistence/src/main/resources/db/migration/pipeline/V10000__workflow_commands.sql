-- Транзакционный outbox команд воркфлоу (ADR 0018, тикет 22).
-- Команда пишется в той же транзакции, что и смена статуса заявки; релей доставляет её
-- в Temporal с at-least-once и повторами. Ссылка на заявку — BIGINT без cross-schema FK.
CREATE SCHEMA IF NOT EXISTS pipeline;

CREATE TABLE pipeline.workflow_commands (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL,
  command_type VARCHAR(24) NOT NULL
    CHECK (command_type IN ('SUBMITTED', 'SIGN', 'DECLINE', 'OFFICER_DECISION', 'ISSUE_MANUALLY')),
  payload JSONB NOT NULL DEFAULT '{}'::jsonb,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'SENT', 'DEAD')),
  attempts SMALLINT NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  sent_at TIMESTAMP WITH TIME ZONE,
  last_error TEXT
);

-- Релей ищет готовые команды по статусу и времени; порядок внутри заявки — по id.
CREATE INDEX idx_workflow_commands_due
  ON pipeline.workflow_commands (status, next_attempt_at, id);
CREATE INDEX idx_workflow_commands_application
  ON pipeline.workflow_commands (application_id, id);
