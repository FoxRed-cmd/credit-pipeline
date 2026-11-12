-- Схема модуля решений: справочник ставок и кредитные решения (ADR 0017).
-- application_id ссылается на applications.credit_applications только по значению.
CREATE SCHEMA IF NOT EXISTS decision;

CREATE TABLE decision.interest_rates (
  id BIGSERIAL PRIMARY KEY,
  score_min SMALLINT NOT NULL UNIQUE,
  score_max SMALLINT NOT NULL CHECK (score_max > score_min),
  rate NUMERIC(5, 2) NOT NULL CHECK (rate > 0)
);

INSERT INTO decision.interest_rates (score_min, score_max, rate) VALUES
  (350, 449, 26.00),
  (450, 599, 22.00),
  (600, 749, 18.50),
  (750, 1000, 15.00);

CREATE TABLE decision.credit_decisions (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL,
  decision VARCHAR(16) NOT NULL CHECK (decision IN ('APPROVED', 'REJECTED')),
  reason TEXT NOT NULL,
  approved_amount NUMERIC(14, 2) CHECK (approved_amount > 0),
  approved_term_months SMALLINT CHECK (approved_term_months BETWEEN 6 AND 84),
  interest_rate NUMERIC(5, 2),
  mode VARCHAR(8) NOT NULL CHECK (mode IN ('AUTO', 'MANUAL')),
  decided_by BIGINT,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT ck_credit_decisions_approved
    CHECK (decision <> 'APPROVED'
           OR (approved_amount IS NOT NULL
               AND approved_term_months IS NOT NULL
               AND interest_rate IS NOT NULL)),
  CONSTRAINT ck_credit_decisions_manual_author
    CHECK (mode <> 'MANUAL' OR decided_by IS NOT NULL)
);

CREATE INDEX idx_credit_decisions_application
  ON decision.credit_decisions (application_id, created_at DESC);
