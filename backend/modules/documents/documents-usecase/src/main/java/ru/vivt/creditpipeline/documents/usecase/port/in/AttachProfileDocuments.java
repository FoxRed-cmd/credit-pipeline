package ru.vivt.creditpipeline.documents.usecase.port.in;

import java.util.List;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

/** Копирование выбранных документов профиля в заявку. */
public interface AttachProfileDocuments {

    List<DocumentWithLink> attach(long applicationId, List<Long> profileDocumentIds);
}
