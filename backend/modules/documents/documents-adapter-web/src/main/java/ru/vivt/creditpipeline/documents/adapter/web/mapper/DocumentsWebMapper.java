package ru.vivt.creditpipeline.documents.adapter.web.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.DocumentDto;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.api.model.PassportRecognitionDto;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.ProfileDocument;
import ru.vivt.creditpipeline.documents.domain.model.RecognizedPassport;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;

/**
 * Единственное место, где сгенерированный {@code DocumentType} встречается с доменным:
 * контракт остаётся неизменным, домен о генераторе не знает.
 */
@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface DocumentsWebMapper {

    @Mapping(target = "id", source = "document.id")
    @Mapping(target = "docType", source = "document.docType", qualifiedByName = "toGeneratedType")
    @Mapping(target = "fileName", source = "document.fileName")
    @Mapping(target = "mimeType", source = "document.mimeType")
    @Mapping(target = "sizeBytes", source = "document.sizeBytes")
    @Mapping(target = "uploadedAt", source = "document.uploadedAt")
    @Mapping(target = "downloadUrl", source = "link.url")
    @Mapping(target = "downloadUrlExpiresAt", source = "link.expiresAt")
    DocumentDto toDto(Document document, PresignedUrl link);

    @Mapping(target = "id", source = "document.id")
    @Mapping(target = "docType", source = "document.docType", qualifiedByName = "toGeneratedType")
    @Mapping(target = "fileName", source = "document.fileName")
    @Mapping(target = "mimeType", source = "document.mimeType")
    @Mapping(target = "sizeBytes", source = "document.sizeBytes")
    @Mapping(target = "uploadedAt", source = "document.uploadedAt")
    @Mapping(target = "downloadUrl", source = "link.url")
    @Mapping(target = "downloadUrlExpiresAt", source = "link.expiresAt")
    @Mapping(target = "sourceProfileDocumentId", ignore = true)
    DocumentDto toDto(ProfileDocument document, PresignedUrl link);

    @Mapping(target = "confident", expression = "java(passport.confident())")
    PassportRecognitionDto toDto(RecognizedPassport passport);

    default ru.vivt.creditpipeline.documents.domain.model.DocumentType toDomainType(DocumentType docType) {
        return docType == null
                ? null
                : ru.vivt.creditpipeline.documents.domain.model.DocumentType.valueOf(docType.name());
    }

    @Named("toGeneratedType")
    default DocumentType toGeneratedType(ru.vivt.creditpipeline.documents.domain.model.DocumentType docType) {
        return docType == null ? null : DocumentType.valueOf(docType.name());
    }
}
