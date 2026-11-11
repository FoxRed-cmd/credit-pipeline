package ru.vivt.creditpipeline.documents.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.port.in.CheckDocumentPackage;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;

/**
 * После отправки заявки сразу проверяет пакет: запускает автопроверку и либо передаёт
 * заявку дальше в скоринг, либо запрашивает недостающие документы.
 *
 * <p>Транзакция по умолчанию присоединяется к транзакции отправки: конвейер продолжает
 * двигаться синхронно, в том же коммите (ADR 0016).
 */
@Service
@Transactional
public class CheckDocumentPackageService implements CheckDocumentPackage {

    private final ApplicationDocumentFlow flow;
    private final DocumentRepository documents;
    private final DocumentPackagePolicy packagePolicy;

    public CheckDocumentPackageService(ApplicationDocumentFlow flow, DocumentRepository documents) {
        this.flow = flow;
        this.documents = documents;
        this.packagePolicy = new DocumentPackagePolicy();
    }

    @Override
    public void check(long applicationId) {
        flow.startDocumentCheck(applicationId);
        flow.finishDocumentCheck(
                applicationId,
                packagePolicy.missing(documents.findDocTypes(applicationId)).stream()
                        .map(DocumentType::name)
                        .toList());
    }
}
