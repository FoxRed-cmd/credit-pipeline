package ru.vivt.creditpipeline.documents.adapter.persistence;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.documents.adapter.persistence.entity.ApplicationDocumentEntity;
import ru.vivt.creditpipeline.documents.adapter.persistence.mapper.ApplicationDocumentPersistenceMapper;
import ru.vivt.creditpipeline.documents.adapter.persistence.repository.ApplicationDocumentJpaRepository;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;

/** JPA-реализация порта метаданных: схема {@code documents}, сущность не выходит наружу. */
@Component
class ApplicationDocumentPersistenceAdapter implements DocumentRepository {

    private final ApplicationDocumentJpaRepository documents;
    private final ApplicationDocumentPersistenceMapper mapper;

    ApplicationDocumentPersistenceAdapter(
            ApplicationDocumentJpaRepository documents, ApplicationDocumentPersistenceMapper mapper) {
        this.documents = documents;
        this.mapper = mapper;
    }

    @Override
    public Document save(Document document) {
        ApplicationDocumentEntity saved = documents.saveAndFlush(mapper.toEntity(document));
        return mapper.toDomain(saved);
    }

    @Override
    public void linkToProfileDocument(long documentId, long profileDocumentId) {
        documents.linkToProfileDocument(documentId, profileDocumentId);
    }

    @Override
    public Optional<Document> findByIdAndApplicationId(long documentId, long applicationId) {
        return documents.findByIdAndApplicationId(documentId, applicationId).map(mapper::toDomain);
    }

    @Override
    public Optional<Document> findByApplicationIdAndSourceProfileDocumentId(
            long applicationId, long sourceProfileDocumentId) {
        return documents
                .findByApplicationIdAndSourceProfileDocumentId(applicationId, sourceProfileDocumentId)
                .map(mapper::toDomain);
    }

    @Override
    public List<Document> findByApplicationId(long applicationId) {
        return documents.findByApplicationIdOrderByUploadedAtAscIdAsc(applicationId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Set<DocumentType> findDocTypes(long applicationId) {
        return documents.findDocTypes(applicationId);
    }

    @Override
    public void delete(Document document) {
        documents.deleteById(document.id());
    }
}
