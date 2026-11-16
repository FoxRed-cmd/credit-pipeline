namespace CreditPipeline;

@doc("Документ клиента или заявки; ссылка на файл presigned на 5 минут.")
model DocumentDto {
  id: int64;
  docType: DocumentType;
  fileName: string;
  mimeType: string;
  sizeBytes: int64;
  uploadedAt: utcDateTime;
  downloadUrl: string;
  downloadUrlExpiresAt: utcDateTime;

  @doc("Документ профиля, из которого сделана копия; пусто у загруженных в заявку напрямую.")
  sourceProfileDocumentId?: int64;
}

@doc("Выбор документов из профиля клиента для приложения к заявке.")
model AttachProfileDocumentsRequest {
  @doc("Идентификаторы документов профиля. Повторное приложение пропускается.")
  documentIds: int64[];
}

@doc("Поля, распознанные на скане паспорта. Непрочитанные и неуверенные значения отсутствуют: их клиент заполняет вручную.")
model PassportRecognitionDto {
  @doc("Фамилия кириллицей в регистре «Фамилия».")
  lastName?: string;

  @doc("Имя.")
  firstName?: string;

  @doc("Отчество, если оно есть в паспорте.")
  middleName?: string;

  @doc("Дата рождения по ISO 8601.")
  birthDate?: plainDate;

  @doc("Серия паспорта — 4 цифры.")
  passportSeries?: string;

  @doc("Номер паспорта — 6 цифр.")
  passportNumber?: string;

  @doc("Все обязательные поля найдены; false — часть полей не распознана, их нужно заполнить вручную.")
  confident: boolean;
}
