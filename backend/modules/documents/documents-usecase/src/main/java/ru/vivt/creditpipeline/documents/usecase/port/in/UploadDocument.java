package ru.vivt.creditpipeline.documents.usecase.port.in;

import ru.vivt.creditpipeline.documents.usecase.command.UploadDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

/** Загрузка документа в заявку: проверка доступа, файла и запись в хранилище. */
public interface UploadDocument {

    DocumentWithLink upload(UploadDocumentCommand command);
}
