namespace CreditPipeline;

@doc("Раскладка скорингового балла по четырём группам факторов.")
model ScoringFactors {
  creditHistory: float64;
  income: float64;
  employment: float64;
  other: float64;
}

@doc("Результат одного расчёта скоринга.")
model ScoringResultDto {
  @doc("Балл от 0 до 1000.")
  score: int32;

  @doc("Показатель долговой нагрузки, проценты.")
  pdn: float64;

  monthlyPayment: float64;
  interestRate: float64;
  factors: ScoringFactors;
  recommendation: Recommendation;

  @doc("Обоснование рекомендации: почему правила передали заявку человеку.")
  recommendationReason?: string;

  createdAt: utcDateTime;

  @doc("Пусто у автоматического расчёта.")
  createdBy?: string;
}
