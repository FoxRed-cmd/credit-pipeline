-- Замок профиля (ADR 0022) — отдельное действие журнала: специалист посмотрел документы,
-- и ФИО, дата рождения и паспорт клиента стали неизменными.
ALTER TABLE audit.audit_log DROP CONSTRAINT audit_log_action_check;

ALTER TABLE audit.audit_log
  ADD CONSTRAINT ck_audit_log_action
  CHECK (action IN ('LOGIN', 'LOGOUT', 'CREATE', 'UPDATE', 'DELETE', 'STATUS_CHANGE',
                    'DECISION', 'SIGN', 'DECLINE', 'EXPIRE', 'ISSUE',
                    'IDENTITY_CODE_SENT', 'IDENTITY_CONFIRMED', 'IDENTITY_FAILED',
                    'PROFILE_LOCKED'));
