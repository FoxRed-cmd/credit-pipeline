-- Отметка последнего изменения набора документов (ADR 0024): сдвигается при добавлении,
-- удалении и замене обязательного документа и сбрасывает проверку, оставляя замок профиля.
ALTER TABLE clients.clients
  ADD COLUMN documents_changed_at TIMESTAMP WITH TIME ZONE;
