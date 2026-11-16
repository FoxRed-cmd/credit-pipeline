package ru.vivt.creditpipeline.documents.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.clients.api.port.ClientDocumentSet;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.usecase.command.UploadProfileDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;

/**
 * Изменение набора документов (ADR 0024): отметка сдвигается при добавлении, удалении и замене
 * обязательного документа; {@code OTHER} и повторная загрузка того же файла её не двигают.
 */
class ProfileDocumentsServiceTest {

    private static final long USER_ID = 7L;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-16T12:00:00Z");
    private static final byte[] PASSPORT = "%PDF-1.7\nпаспорт".getBytes(StandardCharsets.UTF_8);

    private final InMemoryDocuments documents = new InMemoryDocuments();
    private final RecordingDocumentSet documentSet = new RecordingDocumentSet();
    private final ProfileDocumentsService service = new ProfileDocumentsService(
            new FixedCurrentUser(),
            documents,
            new InMemoryStorage(),
            documentSet,
            Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void uploadComputesContentHashAndMovesTheSetChangeForRequiredDocument() {
        ProfileDocument saved = service.upload(
                        new UploadProfileDocumentCommand("passport.pdf", PASSPORT, DocumentType.PASSPORT))
                .document();

        assertThat(saved.contentSha256()).isEqualTo("82977f8c0a8ecca13f5fcf9e14a197c55a039bdcce801e112ce728c4ab9908cc");
        assertThat(documentSet.changes).containsExactly(NOW);
    }

    @Test
    void otherDocumentDoesNotMoveTheSetChange() {
        service.upload(new UploadProfileDocumentCommand("scan.pdf", PASSPORT, DocumentType.OTHER));

        assertThat(documentSet.changes).isEmpty();
    }

    @Test
    void repeatedUploadOfTheSameFileDoesNotMoveTheSetChange() {
        service.upload(new UploadProfileDocumentCommand("passport.pdf", PASSPORT, DocumentType.PASSPORT));
        service.upload(new UploadProfileDocumentCommand("passport-copy.pdf", PASSPORT, DocumentType.PASSPORT));

        assertThat(documentSet.changes).containsExactly(NOW);
        assertThat(documents.storage).hasSize(2);
    }

    @Test
    void uploadOfAnotherVersionMovesTheSetChange() {
        service.upload(new UploadProfileDocumentCommand("passport.pdf", PASSPORT, DocumentType.PASSPORT));
        service.upload(new UploadProfileDocumentCommand(
                "passport.pdf", "%PDF-1.7\nновый паспорт".getBytes(StandardCharsets.UTF_8), DocumentType.PASSPORT));

        assertThat(documentSet.changes).hasSize(2);
    }

    @Test
    void deletingRequiredDocumentMovesTheSetChange() {
        long id = service.upload(new UploadProfileDocumentCommand("passport.pdf", PASSPORT, DocumentType.PASSPORT))
                .document()
                .id();

        service.delete(id);

        assertThat(documentSet.changes).hasSize(2).last().isEqualTo(NOW);
        assertThat(documents.storage).isEmpty();
    }

    @Test
    void deletingOtherDocumentDoesNotMoveTheSetChange() {
        long id = service.upload(new UploadProfileDocumentCommand("scan.pdf", PASSPORT, DocumentType.OTHER))
                .document()
                .id();

        service.delete(id);

        assertThat(documentSet.changes).isEmpty();
    }

    private static final class FixedCurrentUser implements CurrentUserQuery {

        @Override
        public CurrentUser requireCurrentUser() {
            return new CurrentUser(
                    USER_ID,
                    UUID.randomUUID(),
                    "client@example.com",
                    Role.CLIENT,
                    null,
                    null,
                    Instant.parse("2026-11-16T11:00:00Z"));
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
            return storage.get(key);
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

    private static final class InMemoryDocuments implements ProfileDocumentRepository {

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
