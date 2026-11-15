package ru.vivt.creditpipeline.documents.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentStorageKeys;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.port.in.AttachProfileDocuments;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;
import ru.vivt.creditpipeline.documents.usecase.validation.DocumentFileValidator;

/**
 * Подтягивает документы из профиля в заявку копированием объекта в MinIO. Копия живёт
 * независимо от профиля: удаление файла из библиотеки не ломает уже отправленную заявку.
 */
@Service
@Transactional
public class ProfileDocumentAttachmentService implements AttachProfileDocuments {

    private final ApplicationDocumentFlow flow;
    private final DocumentRepository documents;
    private final ProfileDocumentRepository profileDocuments;
    private final DocumentStorage storage;
    private final DocumentPackagePolicy packagePolicy;
    private final Clock clock;

    public ProfileDocumentAttachmentService(
            ApplicationDocumentFlow flow,
            DocumentRepository documents,
            ProfileDocumentRepository profileDocuments,
            DocumentStorage storage,
            Clock clock) {
        this.flow = flow;
        this.documents = documents;
        this.profileDocuments = profileDocuments;
        this.storage = storage;
        this.packagePolicy = new DocumentPackagePolicy();
        this.clock = clock;
    }

    @Override
    public List<DocumentWithLink> attach(long applicationId, List<Long> profileDocumentIds) {
        long userId = flow.requireUploadAllowed(applicationId);
        List<Long> requested = profileDocumentIds.stream().distinct().toList();
        List<ProfileDocument> selected = profileDocuments.findByUserIdAndIds(userId, requested);
        if (selected.size() != requested.size()) {
            throw new DocumentNotFoundException();
        }
        return copy(applicationId, userId, selected);
    }

    private List<DocumentWithLink> copy(long applicationId, long userId, List<ProfileDocument> selected) {
        List<DocumentWithLink> attached = new ArrayList<>();
        boolean copied = false;
        for (ProfileDocument profileDocument : selected) {
            if (documents
                    .findByApplicationIdAndSourceProfileDocumentId(applicationId, profileDocument.id())
                    .isPresent()) {
                continue;
            }
            byte[] content = storage.get(profileDocument.storageKey());
            String extension = DocumentFileValidator.extensionForMimeType(profileDocument.mimeType());
            String storageKey = DocumentStorageKeys.application(applicationId, extension);
            storage.put(storageKey, content, profileDocument.mimeType());
            Document saved = documents.save(new Document(
                    null,
                    applicationId,
                    profileDocument.docType(),
                    profileDocument.fileName(),
                    profileDocument.mimeType(),
                    profileDocument.sizeBytes(),
                    storageKey,
                    userId,
                    OffsetDateTime.now(clock),
                    profileDocument.id()));
            attached.add(new DocumentWithLink(saved, storage.presign(storageKey)));
            copied = true;
        }
        if (copied) {
            flow.documentUploaded(applicationId, packagePolicy.isComplete(documents.findDocTypes(applicationId)));
        }
        return List.copyOf(attached);
    }
}
