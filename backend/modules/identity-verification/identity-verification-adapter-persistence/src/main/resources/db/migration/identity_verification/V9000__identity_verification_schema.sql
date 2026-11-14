-- Схема модуля подтверждения личности (ADR 0017). client_id и application_id
-- ссылаются на чужие схемы только по значению, без FK.
CREATE SCHEMA IF NOT EXISTS identity_verification;

CREATE TABLE identity_verification.identity_verifications (
  id BIGSERIAL PRIMARY KEY,
  client_id BIGINT NOT NULL,
  application_id BIGINT,
  channel VARCHAR(16) NOT NULL CHECK (channel IN ('SMS')),
  code_hash CHAR(64) NOT NULL,
  salt CHAR(32) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'CONFIRMED', 'EXPIRED', 'FAILED')),
  attempts SMALLINT NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 5),
  sent_at TIMESTAMP WITH TIME ZONE NOT NULL,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  confirmed_at TIMESTAMP WITH TIME ZONE,
  valid_until TIMESTAMP WITH TIME ZONE,
  ip VARCHAR(45),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  CONSTRAINT ck_identity_verifications_confirmed
    CHECK (status <> 'CONFIRMED' OR (confirmed_at IS NOT NULL AND valid_until IS NOT NULL))
);

CREATE INDEX idx_identity_verifications_client_created
  ON identity_verification.identity_verifications (client_id, created_at DESC);
CREATE INDEX idx_identity_verifications_client_status_valid
  ON identity_verification.identity_verifications (client_id, status, valid_until);
CREATE INDEX idx_identity_verifications_application
  ON identity_verification.identity_verifications (application_id, sent_at DESC);
