-- Схема модуля заявок: заявка, анкета заёмщика и история статусов (ADR 0017).
-- client_id и changed_by_user_id ссылаются на чужие схемы только по значению.
CREATE SCHEMA IF NOT EXISTS applications;

CREATE SEQUENCE applications.credit_application_number_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE applications.credit_applications (
  id BIGSERIAL PRIMARY KEY,
  number VARCHAR(20) NOT NULL UNIQUE,
  client_id BIGINT NOT NULL,
  amount NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
  term_months SMALLINT NOT NULL CHECK (term_months BETWEEN 6 AND 84),
  purpose VARCHAR(255) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
    CHECK (status IN ('DRAFT', 'SUBMITTED', 'DOCUMENT_CHECK', 'NEEDS_DOCUMENTS', 'SCORING',
                      'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'CANCELLED', 'EXPIRED',
                      'CONTRACT_SIGNED', 'ISSUED')),
  current_score SMALLINT CHECK (current_score BETWEEN 0 AND 1000),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  submitted_at TIMESTAMP WITH TIME ZONE,
  decided_at TIMESTAMP WITH TIME ZONE,
  approval_expires_at TIMESTAMP WITH TIME ZONE,
  CONSTRAINT ck_credit_applications_approval
    CHECK (status <> 'APPROVED' OR approval_expires_at IS NOT NULL)
);

CREATE INDEX idx_credit_applications_status_created
  ON applications.credit_applications (status, created_at DESC);
CREATE INDEX idx_credit_applications_client ON applications.credit_applications (client_id);
CREATE INDEX idx_credit_applications_approval_expires
  ON applications.credit_applications (status, approval_expires_at);

CREATE TABLE applications.borrower_profiles (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL UNIQUE
    REFERENCES applications.credit_applications (id) ON DELETE CASCADE,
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

CREATE TABLE applications.application_status_history (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL REFERENCES applications.credit_applications (id),
  from_status VARCHAR(24),
  to_status VARCHAR(24) NOT NULL,
  event VARCHAR(32) NOT NULL,
  comment TEXT,
  changed_by_user_id BIGINT,
  changed_by_email VARCHAR(255),
  changed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_application_status_history_application
  ON applications.application_status_history (application_id, changed_at);
