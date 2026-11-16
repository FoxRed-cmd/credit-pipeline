package ru.vivt.creditpipeline.documents.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentStorageKeys;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.command.UploadDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.port.in.SyncApplicationDocumentsToProfile;
import ru.vivt.creditpipeline.documents.usecase.port.in.UploadDocument;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;
import ru.vivt.creditpipeline.documents.usecase.result.ValidatedFile;
import ru.vivt.creditpipeline.documents.usecase.validation.DocumentFileValidator;

/**
 * Проверяет доступ и файл, кладёт объект в хранилище и сохраняет метаданные.
 * После сохранения сообщает модулю заявок, стал ли пакет полным.
 *
 * <p>Пока банк ждёт документы ({@code NEEDS_DOCUMENTS}), файл сразу попадает и в личную
 * библиотеку клиента (ADR 0024); в черновике это произойдёт при подаче заявки.
 */
@Service
@Transactional
public class UploadDocumentService implements UploadDocument {

    private final ApplicationDocumentFlow flow;
    private final DocumentRepository documents;
    private final DocumentStorage storage;
    private final SyncApplicationDocumentsToProfile documentsToProfile;
    private final DocumentFileValidator validator;
    private final DocumentPackagePolicy packagePolicy;
    private final Clock clock;

    public UploadDocumentService(
            ApplicationDocumentFlow flow,
            DocumentRepository documents,
            DocumentStorage storage,
            SyncApplicationDocumentsToProfile documentsToProfile,
            Clock clock) {
        this.flow = flow;
        this.documents = documents;
        this.storage = storage;
        this.documentsToProfile = documentsToProfile;
        this.validator = new DocumentFileValidator();
        this.packagePolicy = new DocumentPackagePolicy();
        this.clock = clock;
    }

    @Override
    public DocumentWithLink upload(UploadDocumentCommand command) {
        long applicationId = command.applicationId();
        long uploadedBy = flow.requireUploadAllowed(applicationId);
        ValidatedFile file = validator.validate(command.originalFileName(), command.content());
        String storageKey = DocumentStorageKeys.application(applicationId, file.extension());

        storage.put(storageKey, command.content(), file.mimeType());
        Document saved = documents.save(new Document(
                null,
                applicationId,
                command.docType(),
                file.fileName(),
                file.mimeType(),
                file.sizeBytes(),
                storageKey,
                uploadedBy,
                OffsetDateTime.now(clock),
                null));
        Document result = saved;
        if (flow.awaitingDocuments(applicationId)) {
            Long profileDocumentId = documentsToProfile.sync(applicationId).profileDocumentIdOf(saved.id());
            if (profileDocumentId != null) {
                // Клиент сразу видит, что файл сохранён в профиле: ссылка на оригинал уже есть.
                result = Document.copyOf(saved, profileDocumentId);
            }
        }

        flow.documentUploaded(applicationId, packagePolicy.isComplete(documents.findDocTypes(applicationId)));
        return new DocumentWithLink(result, storage.presign(result.storageKey()));
    }
}
