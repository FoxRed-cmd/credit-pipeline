package ru.vivt.creditpipeline.documents.usecase.result;

import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;

/** Документ профиля и свежая presigned-ссылка на его скачивание. */
public record ProfileDocumentWithLink(ProfileDocument document, PresignedUrl link) {}
