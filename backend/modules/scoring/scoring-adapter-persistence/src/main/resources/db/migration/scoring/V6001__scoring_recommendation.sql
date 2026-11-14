-- Рекомендация кредитной политики к расчёту скоринга (тикет 10): карточка специалиста
-- показывает не только балл, но и причину, по которой заявку передали человеку.
ALTER TABLE scoring.scoring_runs
  ADD COLUMN recommendation VARCHAR(16),
  ADD COLUMN recommendation_reason TEXT,
  ADD CONSTRAINT ck_scoring_runs_recommendation
    CHECK (recommendation IS NULL
           OR recommendation IN ('AUTO_APPROVE', 'AUTO_REJECT', 'MANUAL_REVIEW'));
