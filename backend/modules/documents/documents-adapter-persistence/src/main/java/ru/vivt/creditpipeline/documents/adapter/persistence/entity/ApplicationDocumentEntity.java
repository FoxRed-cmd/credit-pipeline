package ru.vivt.creditpipeline.documents.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

/**
 * Метаданные файла заявки. Связи с {@code accounts.users} и
 * {@code applications.credit_applications} хранятся идентификаторами: это чужие схемы,
 * и модуль не тянет их JPA-ассоциациями.
 */
@Entity
@Table(schema = "documents", name = "application_documents")
public class ApplicationDocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 24)
    private DocumentType docType;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private Integer sizeBytes;

    @Column(name = "storage_key", nullable = false, unique = true, length = 255)
    private String storageKey;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private OffsetDateTime uploadedAt;

    @Column(name = "source_profile_document_id")
    private Long sourceProfileDocumentId;

    protected ApplicationDocumentEntity() {}

    public ApplicationDocumentEntity(
            Long applicationId,
            DocumentType docType,
            String fileName,
            String mimeType,
            Integer sizeBytes,
            String storageKey,
            Long uploadedBy,
            OffsetDateTime uploadedAt,
            Long sourceProfileDocumentId) {
        this.applicationId = applicationId;
        this.docType = docType;
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.storageKey = storageKey;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = uploadedAt;
        this.sourceProfileDocumentId = sourceProfileDocumentId;
    }

    public Long getId() {
        return id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public DocumentType getDocType() {
        return docType;
    }

    public String getFileName() {
        return fileName;
    }

    public String getMimeType() {
        return mimeType;
    }

    public Integer getSizeBytes() {
        return sizeBytes;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public Long getUploadedBy() {
        return uploadedBy;
    }

    public OffsetDateTime getUploadedAt() {
        return uploadedAt;
    }

    public Long getSourceProfileDocumentId() {
        return sourceProfileDocumentId;
    }
}
