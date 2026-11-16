namespace CreditPipeline;

@doc("Текущий пользователь: учётная запись и связанный профиль.")
model MeDto {
  @doc("Заполняется после ленивого создания строки users; в скелете может быть null.")
  id?: int64;

  email: string;
  role: Role;
  clientProfile?: ClientProfileDto;
  employeeProfile?: EmployeeProfileDto;

  @doc("Ожидающая подтверждения смена почты; до перехода по ссылке действует email.")
  pendingEmail?: PendingEmailDto;
}

@doc("Профиль клиента — физического лица, подающего заявку.")
model ClientProfileDto {
  lastName: string;
  firstName: string;
  middleName?: string;
  birthDate: plainDate;
  phone: string;
  passportSeries: string;
  passportNumber: string;

  @doc("Когда сотрудник проверил пакет документов; актуальность — 12 месяцев.")
  documentsVerifiedAt?: utcDateTime;

  @doc("Когда клиент последний раз менял набор обязательных документов; после проверки сбрасывает её.")
  documentsChangedAt?: utcDateTime;

  @doc("Документы актуальны: проверены, не менялись после проверки и не старше 12 месяцев. Только по таким возможно автоодобрение. В ответах /me заполняется всегда; необязательное поле — модель общая с запросом PUT /me/profile.")
  documentsCurrent?: boolean;

  @doc("Когда профиль заблокирован после первого ручного решения: ФИО, дата рождения и паспорт больше не меняются.")
  profileLockedAt?: utcDateTime;
}

@doc("Профиль сотрудника банка.")
model EmployeeProfileDto {
  lastName: string;
  firstName: string;
  middleName?: string;
  position: string;
}
