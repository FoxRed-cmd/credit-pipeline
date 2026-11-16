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
 * Документ личной библиотеки клиента. {@code user_id} — ссылка на
 * {@code accounts.users} по значению: чужие схемы не тянутся JPA-ассоциациями.
 */
@Entity
@Table(schema = "documents", name = "profile_documents")
public class ProfileDocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 24)
    private DocumentType docType;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private Integer sizeBytes;

    /** SHA-256 содержимого; null у строк, загруженных до появления хеша (ADR 0024). */
    @Column(name = "content_sha256", length = 64)
    private String contentSha256;

    @Column(name = "storage_key", nullable = false, unique = true, length = 255)
    private String storageKey;

    @Column(name = "uploaded_at", nullable = false)
    private OffsetDateTime uploadedAt;

    protected ProfileDocumentEntity() {}

    public ProfileDocumentEntity(
            Long userId,
            DocumentType docType,
            String fileName,
            String mimeType,
            Integer sizeBytes,
            String contentSha256,
            String storageKey,
            OffsetDateTime uploadedAt) {
        this.userId = userId;
        this.docType = docType;
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.contentSha256 = contentSha256;
        this.storageKey = storageKey;
        this.uploadedAt = uploadedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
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

    public String getContentSha256() {
        return contentSha256;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public OffsetDateTime getUploadedAt() {
        return uploadedAt;
    }
}
