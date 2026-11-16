package ru.vivt.creditpipeline.notifications.adapter.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchTransactionalEmails;

/**
 * Шедуллер outbox: раз в 30 секунд отправляет пачку уведомлений и пачку транзакционных писем
 * (ADR 0011, ADR 0023). Исключение прохода не останавливает следующие — оно пишется в лог, а
 * незавершённые строки остаются в прежнем состоянии (транзакция откатилась) или получают
 * паузу перед повтором. Очереди независимы: сбой одной не мешает другой.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.relay.enabled", havingValue = "true", matchIfMissing = true)
class NotificationOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(NotificationOutboxRelay.class);

    private final DispatchDeliveries dispatcher;
    private final DispatchTransactionalEmails transactionalDispatcher;

    NotificationOutboxRelay(DispatchDeliveries dispatcher, DispatchTransactionalEmails transactionalDispatcher) {
        this.dispatcher = dispatcher;
        this.transactionalDispatcher = transactionalDispatcher;
    }

    @Scheduled(fixedDelayString = "${app.notifications.relay.interval:30s}")
    void relay() {
        dispatch("уведомлений", dispatcher::dispatchBatch);
        dispatch("транзакционных писем", transactionalDispatcher::dispatchBatch);
    }

    private void dispatch(String queue, IntDispatch dispatch) {
        try {
            int sent = dispatch.dispatch();
            if (sent > 0) {
                log.debug("Outbox {} отправил {} писем", queue, sent);
            }
        } catch (RuntimeException failure) {
            log.warn("Проход почтового outbox ({}) не удался, повторю на следующем интервале", queue, failure);
        }
    }

    @FunctionalInterface
    private interface IntDispatch {
        int dispatch();
    }
}
