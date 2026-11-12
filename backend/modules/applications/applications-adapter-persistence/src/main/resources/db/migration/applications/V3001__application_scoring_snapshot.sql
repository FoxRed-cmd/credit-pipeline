-- Снимок последнего расчёта скоринга в заявке (тикет 06). Полная история — scoring.scoring_runs.
ALTER TABLE applications.credit_applications
  ADD COLUMN current_pdn NUMERIC(5, 2) CHECK (current_pdn BETWEEN 0 AND 100),
  ADD COLUMN current_rate NUMERIC(5, 2) CHECK (current_rate > 0),
  ADD COLUMN monthly_payment NUMERIC(12, 2) CHECK (monthly_payment > 0);
