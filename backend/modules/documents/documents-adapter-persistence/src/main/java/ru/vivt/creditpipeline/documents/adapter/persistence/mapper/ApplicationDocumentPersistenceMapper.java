package ru.vivt.creditpipeline.documents.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.documents.adapter.persistence.entity.ApplicationDocumentEntity;
import ru.vivt.creditpipeline.documents.domain.model.Document;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ApplicationDocumentPersistenceMapper {

    ApplicationDocumentEntity toEntity(Document document);

    Document toDomain(ApplicationDocumentEntity entity);
}
