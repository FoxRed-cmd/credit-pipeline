package ru.vivt.creditpipeline.documents.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;
import ru.vivt.creditpipeline.documents.api.error.UnsupportedMediaTypeException;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.model.RecognizedPassport;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.PassportOcr;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/**
 * Сценарий распознавания: свой документ читается из хранилища и разбирается, чужой не виден,
 * заблокированный профиль закрыт, мусор отвечает «не распознан». Порты — ручные заглушки,
 * Tesseract не нужен.
 */
class PassportRecognitionServiceTest {

    private static final long USER_ID = 7L;
    private static final long DOCUMENT_ID = 42L;
    private static final byte[] SCAN = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};
    private static final List<String> PASSPORT_TEXT = List.of(
            "Фамилия ИВАНОВ",
            "Имя ИВАН",
            "Отчество ИВАНОВИЧ",
            "Дата рождения 01.01.1990",
            "Серия 4509",
            "Номер 123456");

    private final InMemoryDocuments documents = new InMemoryDocuments();
    private final RecordingStorage storage = new RecordingStorage();
    private final FixedOcr ocr = new FixedOcr(PASSPORT_TEXT);
    private final FixedClients clients = new FixedClients(null);
    private final PassportRecognitionService service =
            new PassportRecognitionService(new FixedCurrentUser(), clients, documents, storage, ocr);

    @Test
    void returnsNormalizedFieldsForOwnPassportReadFromStorage() {
        documents.add(document(DocumentType.PASSPORT, "image/png"));

        RecognizedPassport passport = service.recognize(DOCUMENT_ID);

        assertThat(passport.lastName()).isEqualTo("Иванов");
        assertThat(passport.firstName()).isEqualTo("Иван");
        assertThat(passport.middleName()).isEqualTo("Иванович");
        assertThat(passport.birthDate()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(passport.passportSeries()).isEqualTo("4509");
        assertThat(passport.passportNumber()).isEqualTo("123456");
        assertThat(passport.confident()).isTrue();
        assertThat(storage.readKeys).containsExactly("profiles/7/passport.png");
        assertThat(ocr.received).isEqualTo(SCAN);
    }

    @Test
    void foreignDocumentIsNotFound() {
        documents.ownedByAnotherUser();

        assertThatThrownBy(() -> service.recognize(DOCUMENT_ID)).isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    void lockedProfileCannotRecognize() {
        documents.add(document(DocumentType.PASSPORT, "image/png"));
        clients.profile = profile(OffsetDateTime.parse("2026-11-16T12:00:00Z"));

        assertThatThrownBy(() -> service.recognize(DOCUMENT_ID)).isInstanceOf(ProfileLockedException.class);
        assertThat(storage.readKeys).isEmpty();
    }

    @Test
    void nonPassportDocumentIsRejected() {
        documents.add(document(DocumentType.INCOME_PROOF, "image/png"));

        assertThatThrownBy(() -> service.recognize(DOCUMENT_ID))
                .isInstanceOfSatisfying(
                        FieldValidationException.class,
                        exception -> assertThat(exception.getFieldErrors()).containsKey("docId"));
        assertThat(storage.readKeys).isEmpty();
    }

    @Test
    void pdfPassportIsUnsupportedMedia() {
        documents.add(document(DocumentType.PASSPORT, "application/pdf"));

        assertThatThrownBy(() -> service.recognize(DOCUMENT_ID)).isInstanceOf(UnsupportedMediaTypeException.class);
        assertThat(storage.readKeys).isEmpty();
    }

    @Test
    void garbageScanIsNotRecognized() {
        documents.add(document(DocumentType.PASSPORT, "image/jpeg"));
        ocr.lines = List.of("###", "ничего не видно");

        assertThatThrownBy(() -> service.recognize(DOCUMENT_ID)).isInstanceOf(PassportNotRecognizedException.class);
    }

    @Test
    void emptyOcrResultIsNotRecognized() {
        documents.add(document(DocumentType.PASSPORT, "image/jpeg"));
        ocr.lines = List.of();

        assertThatThrownBy(() -> service.recognize(DOCUMENT_ID)).isInstanceOf(PassportNotRecognizedException.class);
    }

    private static ProfileDocument document(DocumentType type, String mimeType) {
        return new ProfileDocument(
                DOCUMENT_ID,
                USER_ID,
                type,
                "scan.png",
                mimeType,
                SCAN.length,
                null,
                "profiles/7/passport.png",
                OffsetDateTime.parse("2026-11-16T10:00:00Z"));
    }

    private static ClientProfile profile(OffsetDateTime lockedAt) {
        return new ClientProfile(
                USER_ID,
                USER_ID,
                "ivanov@example.com",
                "Иванов",
                "Иван",
                null,
                LocalDate.of(1990, 1, 1),
                "+79001234567",
                "4509",
                "123456",
                "4509 *** 123456",
                null,
                null,
                false,
                lockedAt);
    }

    private static final class FixedCurrentUser implements CurrentUserQuery {

        @Override
        public CurrentUser requireCurrentUser() {
            return new CurrentUser(
                    USER_ID,
                    UUID.randomUUID(),
                    "ivanov@example.com",
                    Role.CLIENT,
                    null,
                    null,
                    java.time.Instant.parse("2026-11-16T11:00:00Z"));
        }
    }

    private static final class FixedClients implements ClientDirectory {

        private ClientProfile profile;

        private FixedClients(ClientProfile profile) {
            this.profile = profile;
        }

        @Override
        public Optional<ClientProfile> findByUserId(Long userId) {
            return Optional.ofNullable(profile);
        }

        @Override
        public Optional<ClientProfile> findById(Long clientId) {
            return Optional.ofNullable(profile);
        }

        @Override
        public java.util.Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds) {
            return profile == null ? java.util.Map.of() : java.util.Map.of(profile.id(), profile);
        }

        @Override
        public List<Long> findIdsByLastNameContaining(String fragment) {
            return List.of();
        }

        @Override
        public Optional<Long> findClientIdByUserId(Long userId) {
            return profile == null ? Optional.empty() : Optional.of(profile.id());
        }
    }

    private static final class InMemoryDocuments implements ProfileDocumentRepository {

        private ProfileDocument document;
        private boolean foreign;

        private void add(ProfileDocument document) {
            this.document = document;
        }

        private void ownedByAnotherUser() {
            this.foreign = true;
        }

        @Override
        public ProfileDocument save(ProfileDocument document) {
            this.document = document;
            return document;
        }

        @Override
        public Optional<ProfileDocument> findByIdAndUserId(long documentId, long userId) {
            return foreign || document == null ? Optional.empty() : Optional.of(document);
        }

        @Override
        public List<ProfileDocument> findByUserId(long userId) {
            return document == null ? List.of() : List.of(document);
        }

        @Override
        public List<ProfileDocument> findByUserIdAndIds(long userId, Collection<Long> ids) {
            return findByUserId(userId);
        }

        @Override
        public Optional<ProfileDocument> findByUserIdAndDocTypeAndContentSha256(
                long userId, DocumentType docType, String contentSha256) {
            return Optional.empty();
        }

        @Override
        public void delete(ProfileDocument document) {
            this.document = null;
        }
    }

    private static final class RecordingStorage implements DocumentStorage {

        private final List<String> readKeys = new java.util.ArrayList<>();

        @Override
        public void put(String key, byte[] content, String contentType) {}

        @Override
        public byte[] get(String key) {
            readKeys.add(key);
            return SCAN;
        }

        @Override
        public void delete(String key) {}

        @Override
        public PresignedUrl presign(String key) {
            return new PresignedUrl("http://minio/" + key, OffsetDateTime.parse("2026-11-16T12:05:00Z"));
        }
    }

    private static final class FixedOcr implements PassportOcr {

        private List<String> lines;
        private byte[] received;

        private FixedOcr(List<String> lines) {
            this.lines = lines;
        }

        @Override
        public List<String> readText(byte[] content) {
            this.received = content;
            return lines;
        }
    }
}
