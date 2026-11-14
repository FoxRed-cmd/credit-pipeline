package ru.vivt.creditpipeline.notifications.domain.model;

import java.time.Duration;
import java.util.List;

/**
 * Политика повторов outbox (ADR 0011): пауза после первой ошибки — минута, дальше 5 минут,
 * 15 минут, час и шесть часов; шестая неудача исчерпывает попытки и делает задание
 * {@code DEAD}. Чистая функция времени: её проверяет тест без БД и таймеров.
 */
public final class DeliveryRetryPolicy {

    public static final int MAX_ATTEMPTS = 6;

    private static final List<Duration> DELAYS = List.of(
            Duration.ofMinutes(1),
            Duration.ofMinutes(5),
            Duration.ofMinutes(15),
            Duration.ofHours(1),
            Duration.ofHours(6));

    /** Пауза перед следующим повтором после указанной по счёту неудачи (1…5). */
    public static Duration delayAfter(int failedAttempts) {
        if (failedAttempts < 1 || failedAttempts >= MAX_ATTEMPTS) {
            throw new IllegalArgumentException(
                    "Пауза определена только для неудач 1…%d, получено %d".formatted(MAX_ATTEMPTS - 1, failedAttempts));
        }
        return DELAYS.get(failedAttempts - 1);
    }

    /** Шестая неудача не повторяется: задание уходит в {@code DEAD} до ручного повтора. */
    public static boolean exhausted(int failedAttempts) {
        return failedAttempts >= MAX_ATTEMPTS;
    }

    private DeliveryRetryPolicy() {}
}
