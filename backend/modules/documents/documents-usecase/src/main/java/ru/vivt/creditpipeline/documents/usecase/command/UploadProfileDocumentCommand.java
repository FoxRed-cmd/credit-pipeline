package ru.vivt.creditpipeline.documents.usecase.command;

import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

/** Загрузка файла в личную библиотеку текущего клиента. */
public record UploadProfileDocumentCommand(String originalFileName, byte[] content, DocumentType docType) {}
