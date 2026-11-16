package ru.vivt.creditpipeline.documents.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.documents.usecase.port.in.SyncApplicationDocumentsToProfile;

/**
 * Подача заявки переносит её документы в личную библиотеку клиента (ADR 0024). Слушатель
 * синхронный и работает в транзакции издателя: копии появляются вместе со сменой статуса.
 *
 * <p>Событие приходит и после повторной отправки — перенос идемпотентен, уже связанные
 * документы пропускаются.
 */
@Component
public class ApplicationSubmittedListener {

    private final SyncApplicationDocumentsToProfile documentsToProfile;

    public ApplicationSubmittedListener(SyncApplicationDocumentsToProfile documentsToProfile) {
        this.documentsToProfile = documentsToProfile;
    }

    @EventListener
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        documentsToProfile.sync(event.applicationId());
    }
}
