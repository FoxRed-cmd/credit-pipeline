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
