package ru.vivt.creditpipeline.notifications.adapter.mail;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryRetryPolicy;

/**
 * Общая обвязка повторов для обеих очередей outbox (ADR 0011): считает номер попытки, усекает
 * текст ошибки до размера колонки и решает, будет ли пауза или задание окончательно мёртвое.
 * Запись результата остаётся у репозитория своей очереди — общей у них только политика.
 */
final class DeliveryRetryBookkeeping {

    private static final int MAX_ERROR_LENGTH = 2000;

    private DeliveryRetryBookkeeping() {}

    static Failure decide(OffsetDateTime now, int previousAttempts, RuntimeException failure) {
        int attempts = previousAttempts + 1;
        String error = describe(failure);
        if (DeliveryRetryPolicy.exhausted(attempts)) {
            return new Failure(attempts, null, error);
        }
        return new Failure(attempts, now.plus(DeliveryRetryPolicy.delayAfter(attempts)), error);
    }

    /** Итог неудачной попытки; {@code nextAttemptAt == null} — попытки исчерпаны. */
    record Failure(int attempts, OffsetDateTime nextAttemptAt, String lastError) {

        boolean exhausted() {
            return nextAttemptAt == null;
        }
    }

    private static String describe(RuntimeException failure) {
        String message = failure.getMessage();
        String description = message == null
                ? failure.getClass().getSimpleName()
                : failure.getClass().getSimpleName() + ": " + message;
        return description.length() <= MAX_ERROR_LENGTH ? description : description.substring(0, MAX_ERROR_LENGTH);
    }
}
