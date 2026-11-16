namespace CreditPipeline;

@doc("Заявка в кратком виде — ответ на создание, правку и отправку.")
model ApplicationDto {
  id: int64;

  @doc("Номер вида КЗ-2026-000123, присваивается при создании.")
  number: string;

  status: ApplicationStatus;
  amount: float64;
  termMonths: int32;
  purpose: string;
  createdAt: utcDateTime;
  updatedAt: utcDateTime;
}

@doc("Строка реестра заявок.")
model ApplicationListItemDto {
  id: int64;
  number: string;
  clientName: string;
  amount: float64;
  termMonths: int32;
  status: ApplicationStatus;
  score?: int32;
  pdn?: float64;

  @doc("Цель кредита — подпись строки в списке.")
  purpose?: string;

  @doc("Анкета заёмщика заполнена: от неё зависит подпись действия у черновика.")
  hasBorrowerProfile: boolean;

  @doc("Когда специалист проверил пакет документов клиента; null — пакет ещё не проверяли.")
  documentsVerifiedAt?: utcDateTime;

  @doc("Документы актуальны: проверены, не менялись после проверки и не старше 12 месяцев.")
  documentsCurrent: boolean;

  @doc("Способ последнего кредитного решения; null — решение ещё не принято.")
  decisionMode?: DecisionMode;

  createdAt: utcDateTime;
  updatedAt: utcDateTime;
  decidedAt?: utcDateTime;
}

@doc("Клиент в карточке заявки; паспорт замаскирован.")
model ClientDto {
  id: int64;
  fullName: string;
  phone: string;
  email: string;
  passportMasked: string;
  birthDate?: plainDate;

  @doc("Когда специалист проверил пакет документов; null — пакет ещё не проверяли.")
  documentsVerifiedAt?: utcDateTime;

  @doc("Когда клиент менял набор документов после проверки; null — не менял.")
  documentsChangedAt?: utcDateTime;

  @doc("Документы актуальны: проверены, не менялись после проверки и не старше 12 месяцев.")
  documentsCurrent: boolean;

  @doc("Когда профиль заблокирован после первого ручного решения; null — данные ещё можно менять.")
  profileLockedAt?: utcDateTime;
}

@doc("Анкета заёмщика по конкретной заявке.")
model BorrowerProfileDto {
  monthlyIncome: float64;
  incomeConfirmation: IncomeConfirmation;
  employmentType: EmploymentType;
  employmentStartDate?: plainDate;
  existingMonthlyPayments: float64;
}

@doc("Запрос на создание или изменение анкеты заёмщика.")
model UpsertBorrowerProfileRequest {
  monthlyIncome: float64;
  incomeConfirmation: IncomeConfirmation;
  employmentType: EmploymentType;

  @doc("Обязательна, кроме employmentType = UNEMPLOYED; не позже сегодняшней даты.")
  employmentStartDate?: plainDate;

  existingMonthlyPayments: float64;
}

@doc("Один переход статуса в истории заявки.")
model StatusChangeDto {
  from?: ApplicationStatus;
  to: ApplicationStatus;
  event: string;
  comment?: string;

  @doc("Пусто у системных переходов.")
  changedBy?: string;

  changedAt: utcDateTime;
}

@doc("Агрегат для карточки заявки.")
model ApplicationCardDto {
  id: int64;
  number: string;
  status: ApplicationStatus;
  amount: float64;
  termMonths: int32;
  purpose: string;
  client: ClientDto;
  profile?: BorrowerProfileDto;
  latestScoring?: ScoringResultDto;
  decision?: DecisionDto;

  @doc("Срок действия одобрения; заполнен у одобренных заявок.")
  approvalExpiresAt?: utcDateTime;

  identityVerification?: IdentityVerificationDto;
  contract?: ContractDto;
  documents: DocumentDto[];

  @doc("История переходов от старых к новым.")
  history: StatusChangeDto[];

  @doc("Действия, доступные текущей роли прямо сейчас.")
  allowedOperations: string[];
}

@doc("Запрос на создание заявки.")
model CreateApplicationRequest {
  @doc("Сумма кредита, больше 0 и не больше 5 000 000.")
  amount: float64;

  @doc("Срок в месяцах, от 6 до 84.")
  termMonths: int32;

  @doc("Цель кредита, от 5 до 255 символов.")
  purpose: string;
}

@doc("Запрос на изменение черновика заявки.")
model UpdateApplicationRequest {
  amount: float64;
  termMonths: int32;
  purpose: string;
}

@doc("Отказ клиента от одобренного предложения.")
model DeclineApplicationRequest {
  @doc("Необязательная причина, до 500 символов.")
  reason?: string;
}

@doc("Запрос специалистом дополнительных документов.")
model RequestDocumentsRequest {
  @doc("Комментарий клиенту, обязателен.")
  comment: string;

  documentTypes: DocumentType[];
}
