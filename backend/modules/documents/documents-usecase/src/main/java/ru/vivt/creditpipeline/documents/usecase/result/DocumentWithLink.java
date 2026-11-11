package ru.vivt.creditpipeline.documents.usecase.result;

import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;

/** Сохранённый документ и свежая presigned-ссылка на его скачивание. */
public record DocumentWithLink(Document document, PresignedUrl link) {}
