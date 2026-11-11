namespace CreditPipeline;

@doc("Документ, приложенный к заявке; ссылка на файл presigned на 5 минут.")
model DocumentDto {
  id: int64;
  docType: DocumentType;
  fileName: string;
  mimeType: string;
  sizeBytes: int64;
  uploadedAt: utcDateTime;
  downloadUrl: string;
  downloadUrlExpiresAt: utcDateTime;
}
