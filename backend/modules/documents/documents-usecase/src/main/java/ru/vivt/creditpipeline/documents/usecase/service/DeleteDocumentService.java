package ru.vivt.creditpipeline.documents.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.usecase.port.in.DeleteDocument;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;

/** Удаляет объект из хранилища и строку метаданных. */
@Service
@Transactional
public class DeleteDocumentService implements DeleteDocument {

    private final ApplicationDocumentFlow flow;
    private final DocumentRepository documents;
    private final DocumentStorage storage;

    public DeleteDocumentService(ApplicationDocumentFlow flow, DocumentRepository documents, DocumentStorage storage) {
        this.flow = flow;
        this.documents = documents;
        this.storage = storage;
    }

    @Override
    public void delete(long applicationId, long documentId) {
        flow.requireDeleteAllowed(applicationId);
        Document document = documents
                .findByIdAndApplicationId(documentId, applicationId)
                .orElseThrow(DocumentNotFoundException::new);
        storage.delete(document.storageKey());
        documents.delete(document);
    }
}
