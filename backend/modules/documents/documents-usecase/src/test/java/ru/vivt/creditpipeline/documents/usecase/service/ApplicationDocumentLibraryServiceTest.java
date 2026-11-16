package ru.vivt.creditpipeline.documents.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.clients.api.port.ClientDocumentSet;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.service.ContentHash;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;

/**
 * Перенос документов заявки в личную библиотеку (ADR 0024): файл без источника в профиле
 * копируется и получает ссылку на оригинал, тот же файл повторно не дублируется, другая
 * версия добавляется рядом. Изменение набора узнаёт модуль клиентов.
 */
class ApplicationDocumentLibraryServiceTest {

    private static final long USER_ID = 7L;
    private static final long APPLICATION_ID = 42L;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-16T12:00:00Z");
    private static final byte[] PASSPORT = "%PDF-1.7\nпаспорт".getBytes(StandardCharsets.UTF_8);
    private static final byte[] NEW_PASSPORT = "%PDF-1.7\nновый паспорт".getBytes(StandardCharsets.UTF_8);

    private final InMemoryApplicationDocuments applicationDocuments = new InMemoryApplicationDocuments();
    private final InMemoryProfileDocuments profileDocuments = new InMemoryProfileDocuments();
    private final InMemoryStorage storage = new InMemoryStorage();
    private final RecordingDocumentSet documentSet = new RecordingDocumentSet();
    private final FixedApplicationFlow flow = new FixedApplicationFlow();
    private final ApplicationDocumentLibraryService service = new ApplicationDocumentLibraryService(
            flow,
            applicationDocuments,
            profileDocuments,
            storage,
            documentSet,
            Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void applicationDocumentWithoutSourceIsCopiedToTheLibraryAndLinked() {
        long documentId = applicationDocument(DocumentType.PASSPORT, "passport.pdf", PASSPORT);

        int added = service.sync(APPLICATION_ID).addedToLibrary();

        assertThat(added).isEqualTo(1);
        List<ProfileDocument> library = profileDocuments.findByUserId(USER_ID);
        assertThat(library).hasSize(1);
        ProfileDocument copy = library.get(0);
        assertThat(copy.docType()).isEqualTo(DocumentType.PASSPORT);
        assertThat(copy.fileName()).isEqualTo("passport.pdf");
        assertThat(copy.contentSha256()).isEqualTo(ContentHash.sha256(PASSPORT));
        assertThat(copy.storageKey()).startsWith("profiles/" + USER_ID + "/");
        assertThat(storage.get(copy.storageKey())).isEqualTo(PASSPORT);
        assertThat(applicationDocuments.findById(documentId).orElseThrow().sourceProfileDocumentId())
                .isEqualTo(copy.id());
        assertThat(documentSet.changes).containsExactly(NOW);
    }

    @Test
    void identicalFileIsReusedInsteadOfDuplicated() {
        long first = applicationDocument(DocumentType.PASSPORT, "passport.pdf", PASSPORT);
        service.sync(APPLICATION_ID);
        long second = applicationDocument(DocumentType.PASSPORT, "passport-copy.pdf", PASSPORT);

        int added = service.sync(APPLICATION_ID).addedToLibrary();

        assertThat(added).isZero();
        assertThat(profileDocuments.findByUserId(USER_ID)).hasSize(1);
        long profileDocumentId = profileDocuments.findByUserId(USER_ID).get(0).id();
        assertThat(applicationDocuments.findById(first).orElseThrow().sourceProfileDocumentId())
                .isEqualTo(profileDocumentId);
        // Второй такой же файл уже ссылается на тот же оригинал через первый: уникальный
        // индекс заявки не даёт привязать его повторно, поэтому копия остаётся без ссылки.
        assertThat(applicationDocuments.findById(second).orElseThrow().sourceProfileDocumentId())
                .isNull();
        assertThat(documentSet.changes).hasSize(1);
    }

    @Test
    void anotherVersionOfTheSameTypeIsAddedAlongside() {
        applicationDocument(DocumentType.PASSPORT, "passport.pdf", PASSPORT);
        service.sync(APPLICATION_ID);
        long newer = applicationDocument(DocumentType.PASSPORT, "passport-new.pdf", NEW_PASSPORT);

        int added = service.sync(APPLICATION_ID).addedToLibrary();

        assertThat(added).isEqualTo(1);
        assertThat(profileDocuments.findByUserId(USER_ID)).hasSize(2);
        assertThat(profileDocuments.findByUserId(USER_ID))
                .extracting(ProfileDocument::contentSha256)
                .containsExactlyInAnyOrder(ContentHash.sha256(PASSPORT), ContentHash.sha256(NEW_PASSPORT));
        assertThat(applicationDocuments.findById(newer).orElseThrow().sourceProfileDocumentId())
                .isNotNull();
    }

    @Test
    void repeatedSyncOfLinkedDocumentsChangesNothing() {
        applicationDocument(DocumentType.INCOME_PROOF, "income.pdf", PASSPORT);
        service.sync(APPLICATION_ID);

        int added = service.sync(APPLICATION_ID).addedToLibrary();

        assertThat(added).isZero();
        assertThat(profileDocuments.findByUserId(USER_ID)).hasSize(1);
        assertThat(documentSet.changes).hasSize(1);
    }

    @Test
    void otherDocumentDoesNotMoveTheSetChange() {
        applicationDocument(DocumentType.OTHER, "scan.pdf", PASSPORT);

        service.sync(APPLICATION_ID);

        assertThat(profileDocuments.findByUserId(USER_ID)).hasSize(1);
        assertThat(documentSet.changes).isEmpty();
    }

    private long applicationDocument(DocumentType type, String fileName, byte[] content) {
        String storageKey = "applications/%d/%s-%d.pdf"
                .formatted(APPLICATION_ID, fileName.replace(".pdf", ""), applicationDocuments.nextId);
        storage.put(storageKey, content, "application/pdf");
        Document saved = applicationDocuments.save(new Document(
                null,
                APPLICATION_ID,
                type,
                fileName,
                "application/pdf",
                content.length,
                storageKey,
                USER_ID,
                NOW,
                null));
        return saved.id();
    }

    private static final class FixedApplicationFlow implements ApplicationDocumentFlow {

        @Override
        public long requireUploadAllowed(long applicationId) {
            return USER_ID;
        }

        @Override
        public void requireDeleteAllowed(long applicationId) {}

        @Override
        public void requireVisible(long applicationId) {}

        @Override
        public void startDocumentCheck(long applicationId) {}

        @Override
        public void finishDocumentCheck(long applicationId, List<String> missingTypes) {}

        @Override
        public void documentUploaded(long applicationId, boolean packageComplete) {}

        @Override
        public boolean awaitingDocuments(long applicationId) {
            return false;
        }

        @Override
        public long requireOwnerUserId(long applicationId) {
            assertThat(applicationId).isEqualTo(APPLICATION_ID);
            return USER_ID;
        }
    }

    private static final class RecordingDocumentSet implements ClientDocumentSet {

        private final List<OffsetDateTime> changes = new ArrayList<>();

        @Override
        public void markChanged(long userId, OffsetDateTime changedAt) {
            assertThat(userId).isEqualTo(USER_ID);
            changes.add(changedAt);
        }
    }

    private static final class InMemoryStorage implements DocumentStorage {

        private final Map<String, byte[]> storage = new HashMap<>();

        @Override
        public void put(String key, byte[] content, String contentType) {
            storage.put(key, content);
        }

        @Override
        public byte[] get(String key) {
            byte[] content = storage.get(key);
            assertThat(content).as("объект %s должен существовать", key).isNotNull();
            return content;
        }

        @Override
        public void delete(String key) {
            storage.remove(key);
        }

        @Override
        public PresignedUrl presign(String key) {
            return new PresignedUrl("https://minio/" + key, NOW.plusMinutes(5));
        }
    }

    private static final class InMemoryApplicationDocuments implements DocumentRepository {

        private final Map<Long, Document> storage = new HashMap<>();
        private long nextId = 1;

        @Override
        public Document save(Document document) {
            long id = document.id() == null ? nextId++ : document.id();
            Document saved = new Document(
                    id,
                    document.applicationId(),
                    document.docType(),
                    document.fileName(),
                    document.mimeType(),
                    document.sizeBytes(),
                    document.storageKey(),
                    document.uploadedBy(),
                    document.uploadedAt(),
                    document.sourceProfileDocumentId());
            storage.put(id, saved);
            return saved;
        }

        @Override
        public void linkToProfileDocument(long documentId, long profileDocumentId) {
            Document document = storage.get(documentId);
            storage.put(
                    documentId,
                    new Document(
                            document.id(),
                            document.applicationId(),
                            document.docType(),
                            document.fileName(),
                            document.mimeType(),
                            document.sizeBytes(),
                            document.storageKey(),
                            document.uploadedBy(),
                            document.uploadedAt(),
                            profileDocumentId));
        }

        @Override
        public Optional<Document> findByIdAndApplicationId(long documentId, long applicationId) {
            return findById(documentId).filter(document -> document.applicationId() == applicationId);
        }

        @Override
        public Optional<Document> findByApplicationIdAndSourceProfileDocumentId(
                long applicationId, long sourceProfileDocumentId) {
            return storage.values().stream()
                    .filter(document -> document.applicationId() == applicationId
                            && Long.valueOf(sourceProfileDocumentId).equals(document.sourceProfileDocumentId()))
                    .findFirst();
        }

        @Override
        public List<Document> findByApplicationId(long applicationId) {
            return storage.values().stream()
                    .filter(document -> document.applicationId() == applicationId)
                    .sorted(Comparator.comparing(Document::uploadedAt).thenComparing(Document::id))
                    .toList();
        }

        @Override
        public Set<DocumentType> findDocTypes(long applicationId) {
            return findByApplicationId(applicationId).stream()
                    .map(Document::docType)
                    .collect(Collectors.toSet());
        }

        @Override
        public void delete(Document document) {
            storage.remove(document.id());
        }

        private Optional<Document> findById(long documentId) {
            return Optional.ofNullable(storage.get(documentId));
        }
    }

    private static final class InMemoryProfileDocuments implements ProfileDocumentRepository {

        private final Map<Long, ProfileDocument> storage = new HashMap<>();
        private long nextId = 1;

        @Override
        public ProfileDocument save(ProfileDocument document) {
            long id = document.id() == null ? nextId++ : document.id();
            ProfileDocument saved = new ProfileDocument(
                    id,
                    document.userId(),
                    document.docType(),
                    document.fileName(),
                    document.mimeType(),
                    document.sizeBytes(),
                    document.contentSha256(),
                    document.storageKey(),
                    document.uploadedAt());
            storage.put(id, saved);
            return saved;
        }

        @Override
        public Optional<ProfileDocument> findByIdAndUserId(long documentId, long userId) {
            return Optional.ofNullable(storage.get(documentId)).filter(document -> document.userId() == userId);
        }

        @Override
        public List<ProfileDocument> findByUserId(long userId) {
            return storage.values().stream()
                    .filter(document -> document.userId() == userId)
                    .sorted(Comparator.comparing(ProfileDocument::id))
                    .toList();
        }

        @Override
        public List<ProfileDocument> findByUserIdAndIds(long userId, Collection<Long> ids) {
            return storage.values().stream()
                    .filter(document -> document.userId() == userId && ids.contains(document.id()))
                    .toList();
        }

        @Override
        public Optional<ProfileDocument> findByUserIdAndDocTypeAndContentSha256(
                long userId, DocumentType docType, String contentSha256) {
            return storage.values().stream()
                    .filter(document -> document.userId() == userId
                            && document.docType() == docType
                            && contentSha256.equals(document.contentSha256()))
                    .findFirst();
        }

        @Override
        public void delete(ProfileDocument document) {
            storage.remove(document.id());
        }
    }
}
