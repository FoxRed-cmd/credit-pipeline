package ru.vivt.creditpipeline.documents.internal.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.DocumentDto;
import ru.vivt.creditpipeline.documents.api.StoredDocument;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface DocumentsWebMapper {

    DocumentDto toDto(StoredDocument document);
}
