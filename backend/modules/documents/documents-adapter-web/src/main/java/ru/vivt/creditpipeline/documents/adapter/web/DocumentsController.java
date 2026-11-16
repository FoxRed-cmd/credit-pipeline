package ru.vivt.creditpipeline.documents.adapter.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.vivt.creditpipeline.api.DocumentsApi;
import ru.vivt.creditpipeline.api.model.AttachProfileDocumentsRequest;
import ru.vivt.creditpipeline.api.model.DocumentDto;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.api.model.PassportRecognitionDto;
import ru.vivt.creditpipeline.documents.adapter.web.mapper.DocumentsWebMapper;
import ru.vivt.creditpipeline.documents.api.DocumentLimits;
import ru.vivt.creditpipeline.documents.api.error.DocumentTooLargeException;
import ru.vivt.creditpipeline.documents.usecase.command.UploadDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.command.UploadProfileDocumentCommand;
import ru.vivt.creditpipeline.documents.usecase.port.in.AttachProfileDocuments;
import ru.vivt.creditpipeline.documents.usecase.port.in.DeleteDocument;
import ru.vivt.creditpipeline.documents.usecase.port.in.GetDocument;
import ru.vivt.creditpipeline.documents.usecase.port.in.ProfileDocuments;
import ru.vivt.creditpipeline.documents.usecase.port.in.RecognizePassport;
import ru.vivt.creditpipeline.documents.usecase.port.in.UploadDocument;
import ru.vivt.creditpipeline.documents.usecase.result.DocumentWithLink;

@RestController
public class DocumentsController implements DocumentsApi {

    private final UploadDocument uploadDocument;
    private final GetDocument getDocument;
    private final DeleteDocument deleteDocument;
    private final ProfileDocuments profileDocuments;
    private final AttachProfileDocuments attachProfileDocuments;
    private final RecognizePassport recognizePassport;
    private final DocumentsWebMapper mapper;

    public DocumentsController(
            UploadDocument uploadDocument,
            GetDocument getDocument,
            DeleteDocument deleteDocument,
            ProfileDocuments profileDocuments,
            AttachProfileDocuments attachProfileDocuments,
            RecognizePassport recognizePassport,
            DocumentsWebMapper mapper) {
        this.uploadDocument = uploadDocument;
        this.getDocument = getDocument;
        this.deleteDocument = deleteDocument;
        this.profileDocuments = profileDocuments;
        this.attachProfileDocuments = attachProfileDocuments;
        this.recognizePassport = recognizePassport;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DocumentDto> documentsUploadMyDocument(MultipartFile file, DocumentType docType) {
        requireReadableSize(file);
        var document = profileDocuments.upload(
                new UploadProfileDocumentCommand(file.getOriginalFilename(), read(file), mapper.toDomainType(docType)));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(document.document(), document.link()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<DocumentDto>> documentsListMyDocuments() {
        return ResponseEntity.ok(profileDocuments.list().stream()
                .map(document -> mapper.toDto(document.document(), document.link()))
                .toList());
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<Void> documentsDeleteMyDocument(Long docId) {
        profileDocuments.delete(docId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<PassportRecognitionDto> documentsRecognizePassport(Long docId) {
        return ResponseEntity.ok(mapper.toDto(recognizePassport.recognize(docId)));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DocumentDto> documentsUploadDocument(Long id, MultipartFile file, DocumentType docType) {
        requireReadableSize(file);
        DocumentWithLink document = uploadDocument.upload(
                new UploadDocumentCommand(id, file.getOriginalFilename(), read(file), mapper.toDomainType(docType)));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(document.document(), document.link()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<DocumentDto>> documentsAttachProfileDocuments(
            Long id, AttachProfileDocumentsRequest request) {
        List<DocumentDto> attached = attachProfileDocuments.attach(id, request.getDocumentIds()).stream()
                .map(document -> mapper.toDto(document.document(), document.link()))
                .toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(attached);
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

    private static void requireReadableSize(MultipartFile file) {
        // Размер проверяется до чтения в память; повторно — в валидаторе, до записи в MinIO.
        if (file.getSize() > DocumentLimits.MAX_SIZE_BYTES) {
            throw new DocumentTooLargeException();
        }
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException("Не удалось прочитать загруженный файл", exception);
        }
    }
}
