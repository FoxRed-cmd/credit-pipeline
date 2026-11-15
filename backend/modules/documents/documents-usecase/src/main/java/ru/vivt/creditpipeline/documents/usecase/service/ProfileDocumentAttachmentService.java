package ru.vivt.creditpipeline.documents.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentPackage;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.port.in.AttachProfileDocuments;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

/**
 * Подтягивает документы из профиля в заявку копированием объекта в MinIO. Копия живёт
 * независимо от профиля: удаление файла из библиотеки не ломает уже отправленную заявку.
 */
@Service
@Transactional
public class ProfileDocumentAttachmentService implements AttachProfileDocuments, ApplicationDocumentPackage {

    private static final Map<String, String> EXTENSIONS =
            Map.of("application/pdf", "pdf", "image/jpeg", "jpg", "image/png", "png");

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
        List<ProfileDocument> selected = profileDocuments.findByUserIdAndIds(userId, profileDocumentIds);
        return copy(applicationId, userId, selected);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> missingTypes(long applicationId) {
        return packagePolicy.missing(documents.findDocTypes(applicationId)).stream()
                .map(DocumentType::name)
                .toList();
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
            String extension = EXTENSIONS.getOrDefault(profileDocument.mimeType(), "bin");
            String storageKey = "applications/%d/%s.%s".formatted(applicationId, UUID.randomUUID(), extension);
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
