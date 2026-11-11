package ru.vivt.creditpipeline.documents.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.usecase.port.in.GetDocument;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

/** Видимость заявки проверяет модуль заявок; здесь — чтение метаданных и подпись ссылки. */
@Service
@Transactional
public class GetDocumentService implements GetDocument {

    private final ApplicationDocumentFlow flow;
    private final DocumentRepository documents;
    private final DocumentStorage storage;

    public GetDocumentService(ApplicationDocumentFlow flow, DocumentRepository documents, DocumentStorage storage) {
        this.flow = flow;
        this.documents = documents;
        this.storage = storage;
    }

    @Override
    public DocumentWithLink get(long applicationId, long documentId) {
        flow.requireVisible(applicationId);
        Document document = documents
                .findByIdAndApplicationId(documentId, applicationId)
                .orElseThrow(DocumentNotFoundException::new);
        return new DocumentWithLink(document, storage.presign(document.storageKey()));
    }
}
