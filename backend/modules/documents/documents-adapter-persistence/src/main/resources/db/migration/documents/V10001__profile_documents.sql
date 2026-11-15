-- Личная библиотека документов клиента: файл загружается один раз в профиль и
-- переиспользуется в следующих заявках. Копия в заявке хранит ссылку на источник.
CREATE TABLE documents.profile_documents (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  doc_type VARCHAR(24) NOT NULL
    CHECK (doc_type IN ('PASSPORT', 'INCOME_PROOF', 'EMPLOYMENT_PROOF', 'OTHER')),
  file_name VARCHAR(255) NOT NULL,
  mime_type VARCHAR(100) NOT NULL
    CHECK (mime_type IN ('application/pdf', 'image/jpeg', 'image/png')),
  size_bytes INTEGER NOT NULL CHECK (size_bytes BETWEEN 1 AND 10485760),
  storage_key VARCHAR(255) NOT NULL UNIQUE,
  uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_profile_documents_user ON documents.profile_documents (user_id);

ALTER TABLE documents.application_documents
  ADD COLUMN source_profile_document_id BIGINT;

CREATE UNIQUE INDEX uq_application_documents_source_profile
  ON documents.application_documents (application_id, source_profile_document_id)
  WHERE source_profile_document_id IS NOT NULL;
