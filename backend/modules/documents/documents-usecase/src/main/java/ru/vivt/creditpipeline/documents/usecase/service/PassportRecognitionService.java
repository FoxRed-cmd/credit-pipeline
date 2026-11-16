package ru.vivt.creditpipeline.documents.usecase.service;

import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;
import ru.vivt.creditpipeline.documents.api.error.UnsupportedMediaTypeException;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.model.RecognizedPassport;
import ru.vivt.creditpipeline.documents.domain.service.PassportRecognitionParser;
import ru.vivt.creditpipeline.documents.usecase.port.in.RecognizePassport;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.PassportOcr;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/**
 * Распознавание паспорта: документ ищется только среди своих (чужой — {@code 404}),
 * читается из хранилища по ключу и разбирается локально. Наружу файл не уходит.
 *
 * <p>После замка профиля (ADR 0022) распознавание недоступно: поля всё равно нельзя
 * изменить. Границы типов и MIME проверяются до чтения файла, чтобы не гонять хранилище
 * впустую.
 */
@Service
@Transactional
public class PassportRecognitionService implements RecognizePassport {

    private static final Set<String> RECOGNIZABLE_MIME_TYPES = Set.of("image/jpeg", "image/png");

    private final CurrentUserQuery currentUserQuery;
    private final ClientDirectory clients;
    private final ProfileDocumentRepository documents;
    private final DocumentStorage storage;
    private final PassportOcr ocr;

    public PassportRecognitionService(
            CurrentUserQuery currentUserQuery,
            ClientDirectory clients,
            ProfileDocumentRepository documents,
            DocumentStorage storage,
            PassportOcr ocr) {
        this.currentUserQuery = currentUserQuery;
        this.clients = clients;
        this.documents = documents;
        this.storage = storage;
        this.ocr = ocr;
    }

    @Override
    public RecognizedPassport recognize(long documentId) {
        long userId = currentUserQuery.requireCurrentUser().id();
        ProfileDocument document =
                documents.findByIdAndUserId(documentId, userId).orElseThrow(DocumentNotFoundException::new);
        assertProfileIsNotLocked(userId);
        if (document.docType() != DocumentType.PASSPORT) {
            throw new FieldValidationException(Map.of("docId", "Распознать можно только паспорт"));
        }
        if (!RECOGNIZABLE_MIME_TYPES.contains(document.mimeType())) {
            throw new UnsupportedMediaTypeException("Распознать можно только скан в JPEG или PNG");
        }

        RecognizedPassport recognized =
                PassportRecognitionParser.parse(ocr.readText(storage.get(document.storageKey())));
        if (recognized.isEmpty()) {
            throw new PassportNotRecognizedException();
        }
        return recognized;
    }

    private void assertProfileIsNotLocked(long userId) {
        clients.findByUserId(userId)
                .filter(profile -> profile.profileLockedAt() != null)
                .ifPresent(profile -> {
                    throw new ProfileLockedException();
                });
    }
}
