package ru.vivt.creditpipeline.documents.internal.service;

import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.ApplicationDocumentsView;
import ru.vivt.creditpipeline.applications.api.DocumentSummary;
import ru.vivt.creditpipeline.documents.internal.entity.ApplicationDocumentEntity;
import ru.vivt.creditpipeline.documents.internal.repository.ApplicationDocumentJpaRepository;
import ru.vivt.creditpipeline.documents.internal.storage.DocumentStorage;
import ru.vivt.creditpipeline.documents.internal.storage.PresignedUrl;

/**
 * Срез документов для карточки заявки. Права уже проверены ядром; здесь только чтение
 * метаданных и подпись ссылок.
 */
@Component
public class DocumentCardView implements ApplicationDocumentsView {

    private final ApplicationDocumentJpaRepository documents;
    private final DocumentStorage storage;

    public DocumentCardView(ApplicationDocumentJpaRepository documents, DocumentStorage storage) {
        this.documents = documents;
        this.storage = storage;
    }

    @Override
    public List<DocumentSummary> list(long applicationId) {
        return documents.findByApplicationIdOrderByUploadedAtAscIdAsc(applicationId).stream()
                .map(this::toSummary)
                .toList();
    }

    private DocumentSummary toSummary(ApplicationDocumentEntity document) {
        PresignedUrl link = storage.presign(document.getStorageKey());
        return new DocumentSummary(
                document.getId(),
                document.getDocType().name(),
                document.getFileName(),
                document.getMimeType(),
                document.getSizeBytes(),
                document.getUploadedAt(),
                link.url(),
                link.expiresAt());
    }
}
