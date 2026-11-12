-- Схема модуля аудита: журнал действий пользователей и системы (ADR 0017).
CREATE SCHEMA IF NOT EXISTS audit;

CREATE TABLE audit.audit_log (
  id BIGSERIAL PRIMARY KEY,
  actor_id BIGINT,
  action VARCHAR(48) NOT NULL
    CHECK (action IN ('LOGIN', 'LOGOUT', 'CREATE', 'UPDATE', 'DELETE', 'STATUS_CHANGE',
                      'DECISION', 'SIGN', 'DECLINE', 'EXPIRE', 'ISSUE',
                      'IDENTITY_CODE_SENT', 'IDENTITY_CONFIRMED', 'IDENTITY_FAILED')),
  entity_type VARCHAR(48) NOT NULL,
  entity_id BIGINT,
  details JSONB,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audit_log_created ON audit.audit_log (created_at DESC);
CREATE INDEX idx_audit_log_actor ON audit.audit_log (actor_id);
