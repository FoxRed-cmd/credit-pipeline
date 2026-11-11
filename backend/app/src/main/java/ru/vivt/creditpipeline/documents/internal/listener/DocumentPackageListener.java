package ru.vivt.creditpipeline.documents.internal.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.applications.api.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.documents.internal.repository.ApplicationDocumentJpaRepository;
import ru.vivt.creditpipeline.documents.internal.validation.DocumentPackagePolicy;

/**
 * После отправки заявки сразу проверяет пакет: запускает автопроверку и либо передаёт
 * заявку дальше в скоринг, либо запрашивает недостающие документы.
 */
@Component
public class DocumentPackageListener {

    private final ApplicationDocumentFlow flow;
    private final ApplicationDocumentJpaRepository documents;
    private final DocumentPackagePolicy policy;

    public DocumentPackageListener(
            ApplicationDocumentFlow flow, ApplicationDocumentJpaRepository documents, DocumentPackagePolicy policy) {
        this.flow = flow;
        this.documents = documents;
        this.policy = policy;
    }

    @EventListener
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        long applicationId = event.applicationId();
        flow.startDocumentCheck(applicationId);
        flow.finishDocumentCheck(
                applicationId,
                policy.missing(documents.findDocTypes(applicationId)).stream()
                        .map(DocumentType::name)
                        .toList());
    }
}
