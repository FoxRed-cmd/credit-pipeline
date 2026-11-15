package ru.vivt.creditpipeline.documents.adapter.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.documents.adapter.persistence.entity.ApplicationDocumentEntity;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

public interface ApplicationDocumentJpaRepository extends JpaRepository<ApplicationDocumentEntity, Long> {

    List<ApplicationDocumentEntity> findByApplicationIdOrderByUploadedAtAscIdAsc(Long applicationId);

    Optional<ApplicationDocumentEntity> findByIdAndApplicationId(Long id, Long applicationId);

    Optional<ApplicationDocumentEntity> findByApplicationIdAndSourceProfileDocumentId(
            Long applicationId, Long sourceProfileDocumentId);

    @Query("select distinct document.docType from ApplicationDocumentEntity document "
            + "where document.applicationId = :applicationId")
    Set<DocumentType> findDocTypes(@Param("applicationId") Long applicationId);
}
