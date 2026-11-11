package ru.vivt.creditpipeline.documents.adapter.web;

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
import ru.vivt.creditpipeline.documents.adapter.web.mapper.DocumentsWebMapper;
import ru.vivt.creditpipeline.documents.api.DocumentLimits;
import ru.vivt.creditpipeline.documents.api.error.DocumentTooLargeException;
import ru.vivt.creditpipeline.documents.usecase.command.UploadDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.port.in.DeleteDocument;
import ru.vivt.creditpipeline.documents.usecase.port.in.GetDocument;
import ru.vivt.creditpipeline.documents.usecase.port.in.UploadDocument;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

@RestController
public class DocumentsController implements DocumentsApi {

    private final UploadDocument uploadDocument;
    private final GetDocument getDocument;
    private final DeleteDocument deleteDocument;
    private final DocumentsWebMapper mapper;

    public DocumentsController(
            UploadDocument uploadDocument,
            GetDocument getDocument,
            DeleteDocument deleteDocument,
            DocumentsWebMapper mapper) {
        this.uploadDocument = uploadDocument;
        this.getDocument = getDocument;
        this.deleteDocument = deleteDocument;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DocumentDto> documentsUploadDocument(Long id, MultipartFile file, DocumentType docType) {
        // Размер проверяется до чтения в память; повторно — в валидаторе, до записи в MinIO.
        if (file.getSize() > DocumentLimits.MAX_SIZE_BYTES) {
            throw new DocumentTooLargeException();
        }
        DocumentWithLink document = uploadDocument.upload(
                new UploadDocumentCommand(id, file.getOriginalFilename(), read(file), mapper.toDomainType(docType)));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(document.document(), document.link()));
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<DocumentDto> documentsGetDocument(Long id, Long docId) {
        DocumentWithLink document = getDocument.get(id, docId);
        return ResponseEntity.ok(mapper.toDto(document.document(), document.link()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<Void> documentsDeleteDocument(Long id, Long docId) {
        deleteDocument.delete(id, docId);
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
