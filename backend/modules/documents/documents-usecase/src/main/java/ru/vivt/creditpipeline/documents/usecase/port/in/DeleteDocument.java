package ru.vivt.creditpipeline.documents.usecase.port.in;

/** Удаление документа заявки из хранилища и таблицы метаданных. */
public interface DeleteDocument {

    void delete(long applicationId, long documentId);
}
