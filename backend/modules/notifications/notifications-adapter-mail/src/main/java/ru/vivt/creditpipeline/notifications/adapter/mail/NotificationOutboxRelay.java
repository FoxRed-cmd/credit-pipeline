package ru.vivt.creditpipeline.notifications.adapter.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchDeliveries;

/**
 * Шедуллер outbox: раз в 30 секунд отправляет пачку писем (ADR 0011). Исключение прохода не
 * останавливает следующие — оно пишется в лог, а незавершённые строки остаются в прежнем
 * состоянии (транзакция откатилась) или получают паузу перед повтором.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.relay.enabled", havingValue = "true", matchIfMissing = true)
class NotificationOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(NotificationOutboxRelay.class);

    private final DispatchDeliveries dispatcher;

    NotificationOutboxRelay(DispatchDeliveries dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${app.notifications.relay.interval:30s}")
    void relay() {
        try {
            int sent = dispatcher.dispatchBatch();
            if (sent > 0) {
                log.debug("Outbox отправил {} писем", sent);
            }
        } catch (RuntimeException failure) {
            log.warn("Проход почтового outbox не удался, повторю на следующем интервале", failure);
        }
    }
}
