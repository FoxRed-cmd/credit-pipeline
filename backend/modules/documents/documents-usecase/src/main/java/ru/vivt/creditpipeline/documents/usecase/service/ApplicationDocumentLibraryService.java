package ru.vivt.creditpipeline.documents.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.clients.api.port.ClientDocumentSet;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentStorageKeys;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.service.ContentHash;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.port.in.SyncApplicationDocumentsToProfile;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentSyncResult;
import ru.vivt.creditpipeline.documents.usecase.validation.DocumentFileValidator;

/**
 * Документ, загруженный сразу в заявку, попадает и в личную библиотеку клиента (ADR 0024).
 * Сравнение идёт по SHA-256 содержимого: тот же файл не дублируется, а другая версия того же
 * типа добавляется рядом, старая остаётся. Добавление обязательного документа сдвигает
 * отметку набора через {@link ClientDocumentSet}; привязка идентичного файла — нет.
 *
 * <p>Копия в заявке сохраняет собственный объект в хранилище и живёт независимо: удаление
 * файла из библиотеки её не трогает.
 */
@Service
@Transactional
public class ApplicationDocumentLibraryService implements SyncApplicationDocumentsToProfile {

    private final ApplicationDocumentFlow flow;
    private final DocumentRepository documents;
    private final ProfileDocumentRepository profileDocuments;
    private final DocumentStorage storage;
    private final ClientDocumentSet clientDocuments;
    private final Clock clock;

    public ApplicationDocumentLibraryService(
            ApplicationDocumentFlow flow,
            DocumentRepository documents,
            ProfileDocumentRepository profileDocuments,
            DocumentStorage storage,
            ClientDocumentSet clientDocuments,
            Clock clock) {
        this.flow = flow;
        this.documents = documents;
        this.profileDocuments = profileDocuments;
        this.storage = storage;
        this.clientDocuments = clientDocuments;
        this.clock = clock;
    }

    @Override
    public DocumentSyncResult sync(long applicationId) {
        List<Document> applicationDocuments = documents.findByApplicationId(applicationId);
        if (applicationDocuments.isEmpty()) {
            return DocumentSyncResult.empty();
        }
        long userId = flow.requireOwnerUserId(applicationId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Set<Long> linkedInThisPass = new HashSet<>();
        Map<Long, Long> linkedDocuments = new LinkedHashMap<>();
        int added = 0;
        boolean setChanged = false;
        for (Document document : applicationDocuments) {
            if (document.sourceProfileDocumentId() != null) {
                continue;
            }
            byte[] content = storage.get(document.storageKey());
            String contentSha256 = ContentHash.sha256(content);
            Optional<ProfileDocument> sameFile =
                    profileDocuments.findByUserIdAndDocTypeAndContentSha256(userId, document.docType(), contentSha256);
            if (sameFile.isPresent()) {
                link(applicationId, document, sameFile.get().id(), linkedInThisPass, linkedDocuments);
                continue;
            }
            ProfileDocument copy = copyToLibrary(userId, document, content, contentSha256, now);
            documents.linkToProfileDocument(document.id(), copy.id());
            linkedInThisPass.add(copy.id());
            linkedDocuments.put(document.id(), copy.id());
            added++;
            setChanged |= DocumentPackagePolicy.isRequired(document.docType());
        }
        if (setChanged) {
            clientDocuments.markChanged(userId, now);
        }
        return new DocumentSyncResult(added, Map.copyOf(linkedDocuments));
    }

    /**
     * Ссылка на уже существующий файл библиотеки. Уникальный индекс заявки допускает одну
     * копию на профильный оригинал, поэтому второй такой же файл в той же заявке остаётся без
     * ссылки: он полностью совпадает с уже приложенным.
     */
    private void link(
            long applicationId,
            Document document,
            long profileDocumentId,
            Set<Long> linkedInThisPass,
            Map<Long, Long> linkedDocuments) {
        boolean alreadyLinked = linkedInThisPass.contains(profileDocumentId)
                || documents
                        .findByApplicationIdAndSourceProfileDocumentId(applicationId, profileDocumentId)
                        .isPresent();
        if (alreadyLinked) {
            return;
        }
        documents.linkToProfileDocument(document.id(), profileDocumentId);
        linkedInThisPass.add(profileDocumentId);
        linkedDocuments.put(document.id(), profileDocumentId);
    }

    private ProfileDocument copyToLibrary(
            long userId, Document document, byte[] content, String contentSha256, OffsetDateTime now) {
        String storageKey =
                DocumentStorageKeys.profile(userId, DocumentFileValidator.extensionForMimeType(document.mimeType()));
        storage.put(storageKey, content, document.mimeType());
        return profileDocuments.save(new ProfileDocument(
                null,
                userId,
                document.docType(),
                document.fileName(),
                document.mimeType(),
                document.sizeBytes(),
                contentSha256,
                storageKey,
                document.uploadedAt() == null ? now : document.uploadedAt()));
    }
}
