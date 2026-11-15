package ru.vivt.creditpipeline.documents.usecase.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;

/** Хранилище личной библиотеки документов клиента. */
public interface ProfileDocumentRepository {

    ProfileDocument save(ProfileDocument document);

    Optional<ProfileDocument> findByIdAndUserId(long documentId, long userId);

    List<ProfileDocument> findByUserId(long userId);

    List<ProfileDocument> findByUserIdAndIds(long userId, Collection<Long> ids);

    void delete(ProfileDocument document);
}
