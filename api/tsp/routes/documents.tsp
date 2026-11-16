using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@doc("Тело загрузки документа: файл и его тип.")
model UploadDocumentRequest {
  @doc("PDF, JPEG или PNG размером до 10 МБ.")
  file: HttpPart<File>;

  docType: HttpPart<DocumentType>;
}

@tag("Documents")
@doc("Документы профиля клиента и заявки в MinIO.")
interface Documents {
  @doc("Загрузить документ в профиль клиента, чтобы переиспользовать его в заявках.")
  @post
  @route("/api/v1/me/documents")
  uploadMyDocument(@multipartBody body: UploadDocumentRequest): {
    @statusCode statusCode: 201;
    @body body: DocumentDto;
  };

  @doc("Личная библиотека документов клиента со свежими presigned-ссылками.")
  @get
  @route("/api/v1/me/documents")
  listMyDocuments(): DocumentDto[];

  @doc("Удалить документ из профиля. Уже приложенные к заявкам копии остаются.")
  @delete
  @route("/api/v1/me/documents/{docId}")
  deleteMyDocument(@path docId: int64): {
    @statusCode statusCode: 204;
  };

  @doc("Распознать скан паспорта для предзаполнения профиля. Доступно только для PASSPORT в JPEG или PNG; файл остаётся в хранилище и наружу не передаётся.")
  @post
  @route("/api/v1/me/documents/{docId}/recognize")
  recognizePassport(@path docId: int64): PassportRecognitionDto;

  @doc("Загрузить документ. Доступно до кредитного решения.")
  @post
  @route("/api/v1/applications/{id}/documents")
  uploadDocument(@path id: int64, @multipartBody body: UploadDocumentRequest): {
    @statusCode statusCode: 201;
    @body body: DocumentDto;
  };

  @doc("Подтянуть выбранные документы из профиля в заявку. Копии не зависят от профиля.")
  @post
  @route("/api/v1/applications/{id}/documents/from-profile")
  attachProfileDocuments(@path id: int64, @body body: AttachProfileDocumentsRequest): {
    @statusCode statusCode: 201;
    @body body: DocumentDto[];
  };

  @doc("Получить документ и свежую presigned-ссылку на 5 минут.")
  @get
  @route("/api/v1/applications/{id}/documents/{docId}")
  getDocument(@path id: int64, @path docId: int64): DocumentDto;

  @doc("Удалить документ. Только в DRAFT и NEEDS_DOCUMENTS.")
  @delete
  @route("/api/v1/applications/{id}/documents/{docId}")
  deleteDocument(@path id: int64, @path docId: int64): {
    @statusCode statusCode: 204;
  };
}
