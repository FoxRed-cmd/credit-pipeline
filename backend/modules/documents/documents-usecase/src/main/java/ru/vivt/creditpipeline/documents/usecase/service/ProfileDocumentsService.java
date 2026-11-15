package ru.vivt.creditpipeline.documents.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.domain.model.DocumentStorageKeys;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.usecase.command.UploadProfileDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.port.in.ProfileDocuments;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.result.ProfileDocumentWithLink;
import ru.vivt.creditpipeline.documents.usecase.result.ValidatedFile;
import ru.vivt.creditpipeline.documents.usecase.validation.DocumentFileValidator;

/**
 * Личная библиотека документов: клиент загружает паспорт и справки один раз в профиль,
 * а заявки подтягивают копии. Проверка файла общая с документами заявки.
 */
@Service
@Transactional
public class ProfileDocumentsService implements ProfileDocuments {

    private final CurrentUserQuery currentUserQuery;
    private final ProfileDocumentRepository documents;
    private final DocumentStorage storage;
    private final DocumentFileValidator validator;
    private final Clock clock;

    public ProfileDocumentsService(
            CurrentUserQuery currentUserQuery,
            ProfileDocumentRepository documents,
            DocumentStorage storage,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.documents = documents;
        this.storage = storage;
        this.validator = new DocumentFileValidator();
        this.clock = clock;
    }

    @Override
    public ProfileDocumentWithLink upload(UploadProfileDocumentCommand command) {
        long userId = currentUserQuery.requireCurrentUser().id();
        ValidatedFile file = validator.validate(command.originalFileName(), command.content());
        String storageKey = DocumentStorageKeys.profile(userId, file.extension());

        storage.put(storageKey, command.content(), file.mimeType());
        ProfileDocument saved = documents.save(new ProfileDocument(
                null,
                userId,
                command.docType(),
                file.fileName(),
                file.mimeType(),
                file.sizeBytes(),
                storageKey,
                OffsetDateTime.now(clock)));
        return new ProfileDocumentWithLink(saved, storage.presign(storageKey));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfileDocumentWithLink> list() {
        long userId = currentUserQuery.requireCurrentUser().id();
        return documents.findByUserId(userId).stream()
                .map(document -> new ProfileDocumentWithLink(document, storage.presign(document.storageKey())))
                .toList();
    }

    @Override
    public void delete(long documentId) {
        long userId = currentUserQuery.requireCurrentUser().id();
        ProfileDocument document =
                documents.findByIdAndUserId(documentId, userId).orElseThrow(DocumentNotFoundException::new);
        storage.delete(document.storageKey());
        documents.delete(document);
    }
}
