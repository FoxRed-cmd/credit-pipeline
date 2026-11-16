package ru.vivt.creditpipeline.documents.adapter.persistence.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.documents.adapter.persistence.entity.ProfileDocumentEntity;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

public interface ProfileDocumentJpaRepository extends JpaRepository<ProfileDocumentEntity, Long> {

    List<ProfileDocumentEntity> findByUserIdOrderByUploadedAtAscIdAsc(Long userId);

    List<ProfileDocumentEntity> findByUserIdAndIdIn(Long userId, Collection<Long> ids);

    Optional<ProfileDocumentEntity> findByIdAndUserId(Long id, Long userId);

    Optional<ProfileDocumentEntity> findByUserIdAndDocTypeAndContentSha256(
            Long userId, DocumentType docType, String contentSha256);
}
