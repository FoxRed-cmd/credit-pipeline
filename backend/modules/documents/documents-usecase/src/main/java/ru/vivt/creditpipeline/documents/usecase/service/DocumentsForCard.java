package ru.vivt.creditpipeline.documents.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.model.DocumentSummary;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentsView;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;

/**
 * Срез документов для карточки заявки. Права уже проверены модулем заявок; здесь только
 * чтение метаданных и подпись ссылок.
 */
@Service
@Transactional(readOnly = true)
public class DocumentsForCard implements ApplicationDocumentsView {

    private final DocumentRepository documents;
    private final DocumentStorage storage;

    public DocumentsForCard(DocumentRepository documents, DocumentStorage storage) {
        this.documents = documents;
        this.storage = storage;
    }

    @Override
    public List<DocumentSummary> list(long applicationId) {
        return documents.findByApplicationId(applicationId).stream()
                .map(this::toSummary)
                .toList();
    }

    private DocumentSummary toSummary(Document document) {
        PresignedUrl link = storage.presign(document.storageKey());
        return new DocumentSummary(
                document.id(),
                document.docType().name(),
                document.fileName(),
                document.mimeType(),
                document.sizeBytes(),
                document.uploadedAt(),
                link.url(),
                link.expiresAt(),
                document.sourceProfileDocumentId());
    }
}
