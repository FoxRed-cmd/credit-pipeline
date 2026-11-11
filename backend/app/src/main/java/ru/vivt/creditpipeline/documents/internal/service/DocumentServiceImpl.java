package ru.vivt.creditpipeline.documents.internal.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.applications.api.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.documents.api.DocumentService;
import ru.vivt.creditpipeline.documents.api.StoredDocument;
import ru.vivt.creditpipeline.documents.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.internal.entity.ApplicationDocumentEntity;
import ru.vivt.creditpipeline.documents.internal.repository.ApplicationDocumentJpaRepository;
import ru.vivt.creditpipeline.documents.internal.storage.DocumentStorage;
import ru.vivt.creditpipeline.documents.internal.storage.PresignedUrl;
import ru.vivt.creditpipeline.documents.internal.validation.DocumentFileValidator;
import ru.vivt.creditpipeline.documents.internal.validation.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.internal.validation.ValidatedFile;

@Service
@Transactional
public class DocumentServiceImpl implements DocumentService {

    private final ApplicationDocumentFlow flow;
    private final ApplicationDocumentJpaRepository documents;
    private final DocumentStorage storage;
    private final DocumentFileValidator validator;
    private final DocumentPackagePolicy packagePolicy;
    private final Clock clock;

    public DocumentServiceImpl(
            ApplicationDocumentFlow flow,
            ApplicationDocumentJpaRepository documents,
            DocumentStorage storage,
            DocumentFileValidator validator,
            DocumentPackagePolicy packagePolicy,
            Clock clock) {
        this.flow = flow;
        this.documents = documents;
        this.storage = storage;
        this.validator = validator;
        this.packagePolicy = packagePolicy;
        this.clock = clock;
    }

    @Override
    public StoredDocument upload(long applicationId, String originalFileName, byte[] content, DocumentType docType) {
        long uploadedBy = flow.requireUploadAllowed(applicationId);
        ValidatedFile file = validator.validate(originalFileName, content);
        String storageKey = "applications/%d/%s.%s".formatted(applicationId, UUID.randomUUID(), file.extension());

        storage.put(storageKey, content, file.mimeType());
        ApplicationDocumentEntity saved = documents.saveAndFlush(new ApplicationDocumentEntity(
                applicationId,
                docType,
                file.fileName(),
                file.mimeType(),
                Math.toIntExact(file.sizeBytes()),
                storageKey,
                uploadedBy,
                OffsetDateTime.now(clock)));

        flow.documentUploaded(applicationId, packagePolicy.isComplete(documents.findDocTypes(applicationId)));
        return toStored(saved, storage.presign(storageKey));
    }

    @Override
    public StoredDocument get(long applicationId, long documentId) {
        flow.requireVisible(applicationId);
        ApplicationDocumentEntity document = require(applicationId, documentId);
        return toStored(document, storage.presign(document.getStorageKey()));
    }

    @Override
    public void delete(long applicationId, long documentId) {
        flow.requireDeleteAllowed(applicationId);
        ApplicationDocumentEntity document = require(applicationId, documentId);
        storage.delete(document.getStorageKey());
        documents.delete(document);
    }

    private ApplicationDocumentEntity require(long applicationId, long documentId) {
        return documents
                .findByIdAndApplicationId(documentId, applicationId)
                .orElseThrow(DocumentNotFoundException::new);
    }

    private static StoredDocument toStored(ApplicationDocumentEntity document, PresignedUrl link) {
        return new StoredDocument(
                document.getId(),
                document.getDocType(),
                document.getFileName(),
                document.getMimeType(),
                document.getSizeBytes(),
                document.getUploadedAt(),
                link.url(),
                link.expiresAt());
    }
}
