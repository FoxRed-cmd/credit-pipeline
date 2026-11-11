package ru.vivt.creditpipeline.documents.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.documents.usecase.port.in.CheckDocumentPackage;

/**
 * После отправки заявки сразу запускает автопроверку пакета. Политика комплектности и
 * переходы статусов живут в сценарии и модуле заявок, а не в слушателе.
 */
@Component
public class DocumentPackageListener {

    private final CheckDocumentPackage checkDocumentPackage;

    public DocumentPackageListener(CheckDocumentPackage checkDocumentPackage) {
        this.checkDocumentPackage = checkDocumentPackage;
    }

    @EventListener
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        checkDocumentPackage.check(event.applicationId());
    }
}
