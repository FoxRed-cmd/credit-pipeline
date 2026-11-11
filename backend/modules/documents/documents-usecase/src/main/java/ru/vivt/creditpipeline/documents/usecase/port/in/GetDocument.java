package ru.vivt.creditpipeline.documents.usecase.port.in;

import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

/** Выдача документа заявки со свежей presigned-ссылкой. */
public interface GetDocument {

    DocumentWithLink get(long applicationId, long documentId);
}
