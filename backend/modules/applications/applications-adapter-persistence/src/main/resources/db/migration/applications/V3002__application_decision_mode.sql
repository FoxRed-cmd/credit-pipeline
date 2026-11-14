-- Способ принятия решения по заявке (тикет 10): реестр специалиста фильтрует
-- «авто/ручное». Полная запись решения остаётся в decision.credit_decisions.
ALTER TABLE applications.credit_applications
  ADD COLUMN decision_mode VARCHAR(8)
    CHECK (decision_mode IS NULL OR decision_mode IN ('AUTO', 'MANUAL'));
