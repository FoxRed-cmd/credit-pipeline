package ru.vivt.creditpipeline.documents.usecase.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;

/** Хранилище личной библиотеки документов клиента. */
public interface ProfileDocumentRepository {

    ProfileDocument save(ProfileDocument document);

    Optional<ProfileDocument> findByIdAndUserId(long documentId, long userId);

    List<ProfileDocument> findByUserId(long userId);

    List<ProfileDocument> findByUserIdAndIds(long userId, Collection<Long> ids);

    /**
     * Документ того же типа с тем же содержимым: повторная загрузка того же файла не
     * считается изменением набора и не дублируется в библиотеке (ADR 0024).
     */
    Optional<ProfileDocument> findByUserIdAndDocTypeAndContentSha256(
            long userId, DocumentType docType, String contentSha256);

    /** Есть ли у клиента документ этого типа с тем же содержимым. */
    default boolean existsSameContent(long userId, DocumentType docType, String contentSha256) {
        return findByUserIdAndDocTypeAndContentSha256(userId, docType, contentSha256)
                .isPresent();
    }

    void delete(ProfileDocument document);
}
