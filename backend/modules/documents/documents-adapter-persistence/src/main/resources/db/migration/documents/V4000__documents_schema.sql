-- Схема модуля документов: файлы заявок и их метаданные.
-- application_id и uploaded_by — идентификаторы чужих схем, без внешних ключей (ADR 0017).
CREATE SCHEMA IF NOT EXISTS documents;

CREATE TABLE documents.application_documents (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL,
  doc_type VARCHAR(24) NOT NULL
    CHECK (doc_type IN ('PASSPORT', 'INCOME_PROOF', 'EMPLOYMENT_PROOF', 'OTHER')),
  file_name VARCHAR(255) NOT NULL,
  mime_type VARCHAR(100) NOT NULL
    CHECK (mime_type IN ('application/pdf', 'image/jpeg', 'image/png')),
  size_bytes INTEGER NOT NULL CHECK (size_bytes BETWEEN 1 AND 10485760),
  storage_key VARCHAR(255) NOT NULL UNIQUE,
  uploaded_by BIGINT NOT NULL,
  uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_application_documents_application ON documents.application_documents (application_id);
