namespace CreditPipeline;

@doc("Роль пользователя в системе. Роли выдаёт Keycloak.")
enum Role {
  CLIENT,
  OFFICER,
  ADMIN,
}

@doc("Этап конвейера, в котором находится заявка.")
enum ApplicationStatus {
  DRAFT,
  SUBMITTED,
  DOCUMENT_CHECK,
  NEEDS_DOCUMENTS,
  SCORING,
  UNDER_REVIEW,
  APPROVED,
  REJECTED,
  CANCELLED,
  EXPIRED,
  CONTRACT_SIGNED,
  ISSUED,
}

@doc("Способ подтверждения дохода в анкете заёмщика.")
enum IncomeConfirmation {
  CERTIFICATE,
  BANK_STATEMENT,
  DECLARED,
}

@doc("Тип занятости заёмщика.")
enum EmploymentType {
  PERMANENT,
  FIXED_TERM,
  SELF_EMPLOYED,
  UNEMPLOYED,
}

@doc("Тип приложенного документа.")
enum DocumentType {
  PASSPORT,
  INCOME_PROOF,
  EMPLOYMENT_PROOF,
  OTHER,
}

@doc("Рекомендация правил скоринга.")
enum Recommendation {
  AUTO_APPROVE,
  AUTO_REJECT,
  MANUAL_REVIEW,
}

@doc("Способ принятия кредитного решения.")
enum DecisionMode {
  AUTO,
  MANUAL,
}

@doc("Итог кредитного решения.")
enum DecisionOutcome {
  APPROVED,
  REJECTED,
}

@doc("Тип уведомления.")
enum NotificationType {
  STATUS_CHANGED,
  DOCUMENTS_REQUESTED,
  DECISION_MADE,
  CONTRACT_READY,
}

@doc("Канал доставки внешнего уведомления.")
enum NotificationChannel {
  EMAIL,
  SMS,
}

@doc("Состояние доставки письма из outbox.")
enum DeliveryStatus {
  PENDING,
  SENDING,
  SENT,
  FAILED,
  DEAD,
}

@doc("Ошибка в формате ProblemDetail (RFC 9457).")
model ProblemDetail {
  @doc("Машинный тип ошибки, например /errors/not-found.")
  type: string;

  title: string;
  status: int32;
  detail?: string;
  instance?: string;

  @doc("Ошибки валидации полей.")
  errors?: FieldError[];

  @doc("Остаток попыток ввода одноразового кода.")
  attemptsLeft?: int32;

  @doc("Типы обязательных документов, которых не хватает для отправки заявки.")
  missingDocuments?: DocumentType[];
}

@doc("Ошибка одного поля запроса.")
model FieldError {
  field: string;
  message: string;
}

@doc("Страница результатов с серверной пагинацией.")
model Page<T> {
  content: T[];

  @doc("Номер страницы, начиная с нуля.")
  page: int32;

  size: int32;
  totalElements: int64;
  totalPages: int32;
}
