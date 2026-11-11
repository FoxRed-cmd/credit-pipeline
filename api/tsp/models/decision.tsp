namespace CreditPipeline;

@doc("Решение специалиста по заявке.")
model DecisionRequest {
  decision: DecisionOutcome;

  @doc("Обоснование решения, обязательно.")
  reason: string;

  @doc("Утверждённая сумма; обязательна при одобрении.")
  approvedAmount?: float64;

  @doc("Утверждённый срок; обязателен при одобрении.")
  approvedTermMonths?: int32;
}

@doc("Кредитное решение по заявке.")
model DecisionDto {
  decision: DecisionOutcome;
  reason: string;
  mode: DecisionMode;
  approvedAmount?: float64;
  approvedTermMonths?: int32;
  interestRate?: float64;

  @doc("Пусто у автоматического решения.")
  decidedBy?: string;

  createdAt: utcDateTime;
}

@doc("Договор, сформированный из кредитного решения.")
model ContractDto {
  contractNumber: string;
  amount: float64;
  termMonths: int32;
  interestRate: float64;
  monthlyPayment: float64;
  firstPaymentDate: plainDate;
  createdAt: utcDateTime;
  signedAt?: utcDateTime;
}
