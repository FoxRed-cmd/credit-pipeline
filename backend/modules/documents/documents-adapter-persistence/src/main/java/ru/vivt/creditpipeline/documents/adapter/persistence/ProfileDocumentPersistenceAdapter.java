package ru.vivt.creditpipeline.documents.adapter.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.documents.adapter.persistence.entity.ProfileDocumentEntity;
import ru.vivt.creditpipeline.documents.adapter.persistence.mapper.ProfileDocumentPersistenceMapper;
import ru.vivt.creditpipeline.documents.adapter.persistence.repository.ProfileDocumentJpaRepository;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.usecase.port.out.ProfileDocumentRepository;

/** JPA-реализация личной библиотеки документов клиента. */
@Component
class ProfileDocumentPersistenceAdapter implements ProfileDocumentRepository {

    private final ProfileDocumentJpaRepository documents;
    private final ProfileDocumentPersistenceMapper mapper;

    ProfileDocumentPersistenceAdapter(ProfileDocumentJpaRepository documents, ProfileDocumentPersistenceMapper mapper) {
        this.documents = documents;
        this.mapper = mapper;
    }

    @Override
    public ProfileDocument save(ProfileDocument document) {
        ProfileDocumentEntity saved = documents.saveAndFlush(mapper.toEntity(document));
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<ProfileDocument> findByIdAndUserId(long documentId, long userId) {
        return documents.findByIdAndUserId(documentId, userId).map(mapper::toDomain);
    }

    @Override
    public List<ProfileDocument> findByUserId(long userId) {
        return documents.findByUserIdOrderByUploadedAtAscIdAsc(userId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<ProfileDocument> findByUserIdAndIds(long userId, Collection<Long> ids) {
        return documents.findByUserIdAndIdIn(userId, ids).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Optional<ProfileDocument> findByUserIdAndDocTypeAndContentSha256(
            long userId, DocumentType docType, String contentSha256) {
        return documents
                .findByUserIdAndDocTypeAndContentSha256(userId, docType, contentSha256)
                .map(mapper::toDomain);
    }

    @Override
    public void delete(ProfileDocument document) {
        documents.deleteById(document.id());
    }
}
