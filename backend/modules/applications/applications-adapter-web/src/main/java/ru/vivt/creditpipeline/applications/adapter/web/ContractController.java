package ru.vivt.creditpipeline.applications.adapter.web;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.ContractApi;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetContractPdfUseCase;

/** PDF договора: генерируется при запросе, поэтому файл не хранится в БД или S3. */
@RestController
public class ContractController implements ContractApi {

    private final GetContractPdfUseCase getContractPdf;

    public ContractController(GetContractPdfUseCase getContractPdf) {
        this.getContractPdf = getContractPdf;
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<Resource> contractGetContractPdf(Long id) {
        byte[] pdf = getContractPdf.pdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("contract-%d.pdf".formatted(id))
                                .build()
                                .toString())
                .body(new ByteArrayResource(pdf));
    }
}
