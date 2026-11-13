package ru.vivt.creditpipeline.documents.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy;
import ru.vivt.creditpipeline.documents.usecase.port.in.CheckDocumentPackage;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;

/**
 * После отправки заявки проверяет пакет: запускает автопроверку и либо передаёт заявку
 * дальше в скоринг, либо запрашивает недостающие документы.
 *
 * <p>Метод идемпотентен по статусу: если предыдущий вызов уже скоммитил переход, повтор
 * не делает второй переход, а возвращает текущее состояние заявки. Это позволяет
 * Temporal-активности безопасно повторяться после коммита (ADR 0018).
 */
@Service
@Transactional
public class CheckDocumentPackageService implements CheckDocumentPackage {

    private static final String SUBMITTED = "SUBMITTED";
    private static final String DOCUMENT_CHECK = "DOCUMENT_CHECK";
    private static final String NEEDS_DOCUMENTS = "NEEDS_DOCUMENTS";

    private final ApplicationDocumentFlow flow;
    private final ApplicationScoringView applications;
    private final DocumentRepository documents;
    private final DocumentPackagePolicy packagePolicy;

    public CheckDocumentPackageService(
            ApplicationDocumentFlow flow, ApplicationScoringView applications, DocumentRepository documents) {
        this.flow = flow;
        this.applications = applications;
        this.documents = documents;
        this.packagePolicy = new DocumentPackagePolicy();
    }

    @Override
    public DocumentCheckResult check(long applicationId) {
        ApplicationFacts application = reload(applicationId);

        if (SUBMITTED.equals(application.status())) {
            flow.startDocumentCheck(applicationId);
            application = reload(applicationId);
        }
        if (DOCUMENT_CHECK.equals(application.status())) {
            flow.finishDocumentCheck(applicationId, missingTypes(applicationId));
            application = reload(applicationId);
        }

        return currentResult(application.status());
    }

    private static DocumentCheckResult currentResult(String status) {
        return switch (status) {
            case NEEDS_DOCUMENTS -> DocumentCheckResult.NEEDS_DOCUMENTS;
            case "SCORING",
                    "UNDER_REVIEW",
                    "APPROVED",
                    "REJECTED",
                    "CANCELLED",
                    "EXPIRED",
                    "CONTRACT_SIGNED",
                    "ISSUED" -> DocumentCheckResult.COMPLETE;
            default -> throw new IllegalStateException("Проверка пакета недоступна в статусе " + status);
        };
    }

    private ApplicationFacts reload(long applicationId) {
        return applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
    }

    private List<String> missingTypes(long applicationId) {
        return packagePolicy.missing(documents.findDocTypes(applicationId)).stream()
                .map(DocumentType::name)
                .toList();
    }
}
