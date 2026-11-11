package ru.vivt.creditpipeline.documents.usecase.command;

import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

/** Команда загрузки документа: заявка, исходное имя, содержимое и тип из запроса. */
public record UploadDocumentCommand(
        long applicationId, String originalFileName, byte[] content, DocumentType docType) {}
