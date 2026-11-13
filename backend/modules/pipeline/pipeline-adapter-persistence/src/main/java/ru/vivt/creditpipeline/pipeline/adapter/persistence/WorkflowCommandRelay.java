package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Шедуллер релея: раз в 1–5 секунд запускает отправку пачки команд. Исключение одного
 * прохода не останавливает следующие — оно пишется в лог, а незавершённые строки остаются
 * в {@code PENDING} (транзакция откатилась) или получают backoff.
 */
@Component
@ConditionalOnProperty(name = "app.pipeline.relay.enabled", havingValue = "true", matchIfMissing = true)
class WorkflowCommandRelay {

    private static final Logger log = LoggerFactory.getLogger(WorkflowCommandRelay.class);

    private final WorkflowCommandDispatcher dispatcher;

    WorkflowCommandRelay(WorkflowCommandDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${app.pipeline.relay.interval:2s}")
    void relay() {
        try {
            int sent = dispatcher.dispatchBatch();
            if (sent > 0) {
                log.debug("Релей отправил {} команд воркфлоу", sent);
            }
        } catch (RuntimeException failure) {
            log.warn("Проход релея команд не удался, повторю на следующем интервале", failure);
        }
    }
}
