-- ВРЕМЕННО (ticket 04). Таблицы уведомлений ещё живут в приложении: модуль notifications
-- появится в ticket 05. Тогда эта миграция переедет в
-- notifications-adapter-persistence/src/main/resources/db/migration/notifications/V5000__notifications_schema.sql.
-- TODO(ticket-05): удалить этот файл вместе с переносом notification.* в модуль.
CREATE SCHEMA IF NOT EXISTS notifications;

CREATE TABLE notifications.notifications (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  application_id BIGINT,
  type VARCHAR(24) NOT NULL
    CHECK (type IN ('STATUS_CHANGED', 'DOCUMENTS_REQUESTED', 'DECISION_MADE', 'CONTRACT_READY')),
  subject VARCHAR(255) NOT NULL,
  body TEXT NOT NULL,
  read_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_notifications_user_read ON notifications.notifications (user_id, read_at);

CREATE TABLE notifications.notification_deliveries (
  id BIGSERIAL PRIMARY KEY,
  notification_id BIGINT NOT NULL REFERENCES notifications.notifications (id),
  channel VARCHAR(16) NOT NULL CHECK (channel IN ('EMAIL', 'SMS')),
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED', 'DEAD')),
  attempts SMALLINT NOT NULL DEFAULT 0,
  next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  last_error TEXT,
  sent_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT uq_notification_deliveries_channel UNIQUE (notification_id, channel)
);

CREATE INDEX idx_notification_deliveries_status_next
  ON notifications.notification_deliveries (status, next_attempt_at);
