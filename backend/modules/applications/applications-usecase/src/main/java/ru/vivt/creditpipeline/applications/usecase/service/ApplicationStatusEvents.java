package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import ru.vivt.creditpipeline.applications.api.event.ApplicationStatusChangedEvent;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/**
 * Одна точка публикации события смены статуса: сервисы переходов не собирают его поля
 * по отдельности, поэтому новое поле события не требует правок в семи сценариях.
 */
final class ApplicationStatusEvents {

    static void publish(ApplicationEventPublisher publisher, CreditApplication saved, OffsetDateTime at) {
        publisher.publishEvent(new ApplicationStatusChangedEvent(
                saved.id(), saved.clientId(), saved.number(), saved.status().name(), at));
    }

    private ApplicationStatusEvents() {}
}
