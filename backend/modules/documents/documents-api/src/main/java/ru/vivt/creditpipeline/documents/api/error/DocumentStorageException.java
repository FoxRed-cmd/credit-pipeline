package ru.vivt.creditpipeline.documents.api.error;

/** MinIO недоступен: {@code 503 /errors/storage-unavailable}. */
public class DocumentStorageException extends RuntimeException {

    public DocumentStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
