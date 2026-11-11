-- Схема кредитного конвейера (спека 02).
-- PostgreSQL 16; тесты применяют ту же миграцию к контейнеру PostgreSQL 16.

CREATE TABLE users (
  id BIGSERIAL PRIMARY KEY,
  keycloak_id UUID NOT NULL UNIQUE,
  email VARCHAR(255) NOT NULL UNIQUE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE clients (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE REFERENCES users (id),
  last_name VARCHAR(100) NOT NULL,
  first_name VARCHAR(100) NOT NULL,
  middle_name VARCHAR(100),
  birth_date DATE NOT NULL,
  phone VARCHAR(20) NOT NULL,
  passport_series CHAR(4) NOT NULL,
  passport_number CHAR(6) NOT NULL,
  documents_verified_at TIMESTAMP WITH TIME ZONE,
  CONSTRAINT uq_clients_passport UNIQUE (passport_series, passport_number)
);

CREATE TABLE employees (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE REFERENCES users (id),
  last_name VARCHAR(100) NOT NULL,
  first_name VARCHAR(100) NOT NULL,
  middle_name VARCHAR(100),
  position VARCHAR(100) NOT NULL
);

CREATE TABLE credit_applications (
  id BIGSERIAL PRIMARY KEY,
  number VARCHAR(20) NOT NULL UNIQUE,
  client_id BIGINT NOT NULL REFERENCES clients (id),
  amount NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
  term_months SMALLINT NOT NULL CHECK (term_months BETWEEN 6 AND 84),
  purpose VARCHAR(255) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    CHECK (status IN ('DRAFT', 'SUBMITTED', 'DOCUMENT_CHECK', 'NEEDS_DOCUMENTS', 'SCORING',
                      'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'CANCELLED', 'EXPIRED',
                      'CONTRACT_SIGNED', 'ISSUED')),
  current_score SMALLINT CHECK (current_score BETWEEN 0 AND 1000),
  current_pdn NUMERIC(5, 2) CHECK (current_pdn BETWEEN 0 AND 100),
  current_rate NUMERIC(5, 2),
  monthly_payment NUMERIC(12, 2),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  submitted_at TIMESTAMP WITH TIME ZONE,
  decided_at TIMESTAMP WITH TIME ZONE,
  approval_expires_at TIMESTAMP WITH TIME ZONE,
  CONSTRAINT ck_credit_applications_approval
    CHECK (status <> 'APPROVED' OR approval_expires_at IS NOT NULL)
);

CREATE INDEX idx_credit_applications_status_created
  ON credit_applications (status, created_at DESC);
CREATE INDEX idx_credit_applications_client ON credit_applications (client_id);
CREATE INDEX idx_credit_applications_approval_expires
  ON credit_applications (status, approval_expires_at);

CREATE SEQUENCE credit_application_number_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE borrower_profiles (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL UNIQUE REFERENCES credit_applications (id) ON DELETE CASCADE,
  monthly_income NUMERIC(12, 2) NOT NULL CHECK (monthly_income > 0),
  income_confirmation VARCHAR(16) NOT NULL
    CHECK (income_confirmation IN ('CERTIFICATE', 'BANK_STATEMENT', 'DECLARED')),
  employment_type VARCHAR(24) NOT NULL
    CHECK (employment_type IN ('PERMANENT', 'FIXED_TERM', 'SELF_EMPLOYED', 'UNEMPLOYED')),
  employment_start_date DATE,
  existing_monthly_payments NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (existing_monthly_payments >= 0),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT ck_borrower_profiles_employment
    CHECK (employment_type = 'UNEMPLOYED' OR employment_start_date IS NOT NULL)
);

CREATE TABLE application_documents (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL REFERENCES credit_applications (id),
  doc_type VARCHAR(24) NOT NULL
    CHECK (doc_type IN ('PASSPORT', 'INCOME_PROOF', 'EMPLOYMENT_PROOF', 'OTHER')),
  file_name VARCHAR(255) NOT NULL,
  mime_type VARCHAR(100) NOT NULL
    CHECK (mime_type IN ('application/pdf', 'image/jpeg', 'image/png')),
  size_bytes INTEGER NOT NULL CHECK (size_bytes BETWEEN 1 AND 10485760),
  storage_key VARCHAR(255) NOT NULL UNIQUE,
  uploaded_by BIGINT NOT NULL REFERENCES users (id),
  uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_application_documents_application ON application_documents (application_id);

CREATE TABLE scoring_runs (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL REFERENCES credit_applications (id),
  score SMALLINT NOT NULL CHECK (score BETWEEN 0 AND 1000),
  pdn NUMERIC(5, 2) NOT NULL CHECK (pdn BETWEEN 0 AND 100),
  monthly_payment NUMERIC(12, 2) NOT NULL,
  factor_credit_history NUMERIC(4, 3) NOT NULL CHECK (factor_credit_history BETWEEN 0 AND 1),
  factor_income NUMERIC(4, 3) NOT NULL CHECK (factor_income BETWEEN 0 AND 1),
  factor_employment NUMERIC(4, 3) NOT NULL CHECK (factor_employment BETWEEN 0 AND 1),
  factor_other NUMERIC(4, 3) NOT NULL CHECK (factor_other BETWEEN 0 AND 1),
  bureau_summary JSONB,
  model_version VARCHAR(16) NOT NULL DEFAULT 'v1',
  created_by BIGINT REFERENCES users (id),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_scoring_runs_application_created
  ON scoring_runs (application_id, created_at DESC);

CREATE TABLE credit_decisions (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL REFERENCES credit_applications (id),
  decision VARCHAR(16) NOT NULL CHECK (decision IN ('APPROVED', 'REJECTED')),
  reason TEXT NOT NULL,
  approved_amount NUMERIC(14, 2) CHECK (approved_amount > 0),
  approved_term_months SMALLINT CHECK (approved_term_months BETWEEN 6 AND 84),
  interest_rate NUMERIC(5, 2),
  mode VARCHAR(8) NOT NULL CHECK (mode IN ('AUTO', 'MANUAL')),
  decided_by BIGINT REFERENCES users (id),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT ck_credit_decisions_approved
    CHECK (decision <> 'APPROVED' OR (approved_amount IS NOT NULL
      AND approved_term_months IS NOT NULL AND interest_rate IS NOT NULL)),
  CONSTRAINT ck_credit_decisions_manual
    CHECK (mode <> 'MANUAL' OR decided_by IS NOT NULL)
);

CREATE TABLE credit_contracts (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL UNIQUE REFERENCES credit_applications (id),
  decision_id BIGINT NOT NULL UNIQUE REFERENCES credit_decisions (id),
  contract_number VARCHAR(32) NOT NULL UNIQUE,
  amount NUMERIC(12, 2) NOT NULL,
  monthly_payment NUMERIC(12, 2) NOT NULL,
  term_months SMALLINT NOT NULL,
  interest_rate NUMERIC(5, 2) NOT NULL,
  first_payment_date DATE NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  signed_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE notifications (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users (id),
  application_id BIGINT REFERENCES credit_applications (id),
  type VARCHAR(24) NOT NULL
    CHECK (type IN ('STATUS_CHANGED', 'DOCUMENTS_REQUESTED', 'DECISION_MADE', 'CONTRACT_READY')),
  subject VARCHAR(255) NOT NULL,
  body TEXT NOT NULL,
  read_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_notifications_user_read ON notifications (user_id, read_at);

CREATE TABLE application_status_history (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL REFERENCES credit_applications (id),
  from_status VARCHAR(24),
  to_status VARCHAR(24) NOT NULL,
  event VARCHAR(32) NOT NULL,
  comment TEXT,
  changed_by BIGINT REFERENCES users (id),
  changed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_application_status_history_application
  ON application_status_history (application_id, changed_at);

CREATE TABLE audit_log (
  id BIGSERIAL PRIMARY KEY,
  actor_id BIGINT REFERENCES users (id),
  action VARCHAR(48) NOT NULL
    CHECK (action IN ('LOGIN', 'LOGOUT', 'CREATE', 'UPDATE', 'DELETE', 'STATUS_CHANGE',
                      'DECISION', 'SIGN', 'DECLINE', 'EXPIRE', 'ISSUE',
                      'IDENTITY_CODE_SENT', 'IDENTITY_CONFIRMED', 'IDENTITY_FAILED')),
  entity_type VARCHAR(48) NOT NULL,
  entity_id BIGINT,
  details JSONB,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audit_log_created ON audit_log (created_at DESC);
CREATE INDEX idx_audit_log_actor ON audit_log (actor_id);

CREATE TABLE interest_rates (
  id BIGSERIAL PRIMARY KEY,
  score_min SMALLINT NOT NULL UNIQUE,
  score_max SMALLINT NOT NULL CHECK (score_max > score_min),
  rate NUMERIC(5, 2) NOT NULL CHECK (rate > 0)
);

INSERT INTO interest_rates (score_min, score_max, rate) VALUES
  (350, 449, 26.00),
  (450, 599, 22.00),
  (600, 749, 18.50),
  (750, 1000, 15.00);

CREATE TABLE notification_deliveries (
  id BIGSERIAL PRIMARY KEY,
  notification_id BIGINT NOT NULL REFERENCES notifications (id),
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
  ON notification_deliveries (status, next_attempt_at);

CREATE TABLE identity_verifications (
  id BIGSERIAL PRIMARY KEY,
  client_id BIGINT NOT NULL REFERENCES clients (id),
  application_id BIGINT REFERENCES credit_applications (id),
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
  CONSTRAINT ck_identity_verifications_confirmed
    CHECK (status <> 'CONFIRMED' OR (confirmed_at IS NOT NULL AND valid_until IS NOT NULL))
);

CREATE INDEX idx_identity_verifications_client_created
  ON identity_verifications (client_id, sent_at DESC);
CREATE INDEX idx_identity_verifications_client_status
  ON identity_verifications (client_id, status, valid_until);
