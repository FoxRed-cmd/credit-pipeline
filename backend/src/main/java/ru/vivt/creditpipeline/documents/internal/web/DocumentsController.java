package ru.vivt.creditpipeline.documents.internal.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.vivt.creditpipeline.api.DocumentsApi;
import ru.vivt.creditpipeline.api.model.DocumentDto;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.documents.api.DocumentLimits;
import ru.vivt.creditpipeline.documents.api.DocumentService;
import ru.vivt.creditpipeline.documents.api.StoredDocument;
import ru.vivt.creditpipeline.documents.error.DocumentTooLargeException;
import ru.vivt.creditpipeline.documents.internal.mapper.DocumentsWebMapper;

@RestController
public class DocumentsController implements DocumentsApi {

    private final DocumentService documents;
    private final DocumentsWebMapper mapper;

    public DocumentsController(DocumentService documents, DocumentsWebMapper mapper) {
        this.documents = documents;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DocumentDto> documentsUploadDocument(Long id, MultipartFile file, DocumentType docType) {
        // Размер проверяется до чтения в память; повторно — в валидаторе, до записи в MinIO.
        if (file.getSize() > DocumentLimits.MAX_SIZE_BYTES) {
            throw new DocumentTooLargeException();
        }
        StoredDocument document = documents.upload(id, file.getOriginalFilename(), read(file), docType);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(document));
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<DocumentDto> documentsGetDocument(Long id, Long docId) {
        return ResponseEntity.ok(mapper.toDto(documents.get(id, docId)));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<Void> documentsDeleteDocument(Long id, Long docId) {
        documents.delete(id, docId);
        return ResponseEntity.noContent().build();
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException("Не удалось прочитать загруженный файл", exception);
        }
    }
}
