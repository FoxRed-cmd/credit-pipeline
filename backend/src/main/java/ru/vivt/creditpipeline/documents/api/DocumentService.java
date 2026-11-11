package ru.vivt.creditpipeline.documents.api;

import ru.vivt.creditpipeline.api.model.DocumentType;

/** Сценарии работы с документами заявки. */
public interface DocumentService {

    /**
     * Проверяет доступ и файл, кладёт объект в хранилище и сохраняет метаданные.
     * После сохранения сообщает ядру, стал ли пакет полным.
     */
    StoredDocument upload(long applicationId, String originalFileName, byte[] content, DocumentType docType);

    /** Возвращает свежую presigned-ссылку на 5 минут. */
    StoredDocument get(long applicationId, long documentId);

    /** Удаляет объект из хранилища и строку метаданных. */
    void delete(long applicationId, long documentId);
}
