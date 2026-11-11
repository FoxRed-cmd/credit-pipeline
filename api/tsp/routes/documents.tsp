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
@doc("Документы заявки в MinIO.")
interface Documents {
  @doc("Загрузить документ. Доступно до кредитного решения.")
  @post
  @route("/api/v1/applications/{id}/documents")
  uploadDocument(@path id: int64, @multipartBody body: UploadDocumentRequest): {
    @statusCode statusCode: 201;
    @body body: DocumentDto;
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
