package ru.vivt.creditpipeline.documents.usecase.port.in;

import java.util.List;
import ru.vivt.creditpipeline.documents.usecase.command.UploadProfileDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.result.ProfileDocumentWithLink;

/** Личная библиотека документов клиента: загрузка, список и удаление. */
public interface ProfileDocuments {

    ProfileDocumentWithLink upload(UploadProfileDocumentCommand command);

    List<ProfileDocumentWithLink> list();

    void delete(long documentId);
}
