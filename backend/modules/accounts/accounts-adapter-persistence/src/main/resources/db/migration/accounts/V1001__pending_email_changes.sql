-- Ожидающие подтверждения смены почты (ADR 0023): новый адрес вступает в силу только после
-- перехода по ссылке из письма. В колонке token_hash лежит HMAC-SHA256 с серверным секретом,
-- сам токен в базу не попадает. Активное ожидание (used_at IS NULL) у пользователя одно:
-- новое письмо заменяет предыдущее, поэтому уникальность частичная, а подтверждённые строки
-- остаются, чтобы повторный переход по ссылке получал понятный ответ, а не «не найдено».
CREATE TABLE accounts.pending_email_changes (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES accounts.users (id),
  new_email VARCHAR(255) NOT NULL,
  token_hash CHAR(64) NOT NULL,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  used_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT uq_pending_email_changes_token UNIQUE (token_hash)
);

CREATE UNIQUE INDEX uq_pending_email_changes_active_user
  ON accounts.pending_email_changes (user_id) WHERE used_at IS NULL;

CREATE INDEX idx_pending_email_changes_user_used
  ON accounts.pending_email_changes (user_id, used_at DESC);
