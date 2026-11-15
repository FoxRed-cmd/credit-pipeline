package ru.vivt.creditpipeline.documents.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentPackage;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;

/** Комплектность пакета для карточки и отправки заявки: только чтение типов документов. */
@Service
@Transactional(readOnly = true)
public class DocumentPackageQuery implements ApplicationDocumentPackage {

    private final DocumentRepository documents;
    private final DocumentPackagePolicy packagePolicy;

    public DocumentPackageQuery(DocumentRepository documents) {
        this.documents = documents;
        this.packagePolicy = new DocumentPackagePolicy();
    }

    @Override
    public List<String> missingTypes(long applicationId) {
        return packagePolicy.missing(documents.findDocTypes(applicationId)).stream()
                .map(DocumentType::name)
                .toList();
    }
}
