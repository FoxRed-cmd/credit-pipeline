-- Схема модуля скоринга: история расчётов балла, ПДН и факторов (ADR 0017).
-- application_id ссылается на applications.credit_applications только по значению.
CREATE SCHEMA IF NOT EXISTS scoring;

CREATE TABLE scoring.scoring_runs (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL,
  score SMALLINT NOT NULL CHECK (score BETWEEN 0 AND 1000),
  pdn NUMERIC(5, 2) NOT NULL CHECK (pdn BETWEEN 0 AND 100),
  monthly_payment NUMERIC(12, 2) NOT NULL CHECK (monthly_payment > 0),
  factor_credit_history NUMERIC(4, 3) NOT NULL CHECK (factor_credit_history BETWEEN 0 AND 1),
  factor_income NUMERIC(4, 3) NOT NULL CHECK (factor_income BETWEEN 0 AND 1),
  factor_employment NUMERIC(4, 3) NOT NULL CHECK (factor_employment BETWEEN 0 AND 1),
  factor_other NUMERIC(4, 3) NOT NULL CHECK (factor_other BETWEEN 0 AND 1),
  bureau_summary JSONB,
  model_version VARCHAR(16) NOT NULL DEFAULT 'v1',
  created_by BIGINT,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_scoring_runs_application ON scoring.scoring_runs (application_id, created_at DESC);
