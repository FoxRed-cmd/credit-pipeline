package ru.vivt.creditpipeline.documents.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.documents.adapter.persistence.entity.ProfileDocumentEntity;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ProfileDocumentPersistenceMapper {

    ProfileDocumentEntity toEntity(ProfileDocument document);

    ProfileDocument toDomain(ProfileDocumentEntity entity);
}
