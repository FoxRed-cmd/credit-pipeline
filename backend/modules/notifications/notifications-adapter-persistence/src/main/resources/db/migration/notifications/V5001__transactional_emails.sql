-- Транзакционные письма (ADR 0023): не «Уведомление» в личном списке, а часть сценария —
-- подтверждение нового адреса почты и сообщение прежнему адресу. Отдельная очередь, потому
-- что notification_deliveries.notification_id NOT NULL и требует видимой строки уведомления.
-- Состояния и повторы повторяют outbox доставок (ADR 0011); таблица notifications.notifications
-- не затрагивается.
CREATE TABLE notifications.transactional_emails (
  id BIGSERIAL PRIMARY KEY,
  recipient VARCHAR(255) NOT NULL,
  template VARCHAR(40) NOT NULL
    CHECK (template IN ('EMAIL_CHANGE_CONFIRMATION', 'EMAIL_CHANGED_NOTICE')),
  parameters TEXT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED', 'DEAD')),
  attempts SMALLINT NOT NULL DEFAULT 0,
  next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  last_error TEXT,
  sent_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_transactional_emails_status_next
  ON notifications.transactional_emails (status, next_attempt_at);
