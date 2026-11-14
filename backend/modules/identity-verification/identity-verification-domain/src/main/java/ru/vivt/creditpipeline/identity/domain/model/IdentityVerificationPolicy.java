package ru.vivt.creditpipeline.identity.domain.model;

import java.time.Duration;

/** Сроки и лимиты подтверждения личности из спеки 01, §3.3. */
public final class IdentityVerificationPolicy {

    /** Код живёт 5 минут. */
    public static final Duration CODE_TTL = Duration.ofMinutes(5);

    /** Успешное подтверждение действует 15 минут. */
    public static final Duration VALIDITY = Duration.ofMinutes(15);

    /** Не больше одной отправки в 60 секунд. */
    public static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);

    /** Не больше 5 отправок за 15 минут. */
    public static final int MAX_SENDS = 5;

    public static final Duration SEND_WINDOW = Duration.ofMinutes(15);

    /** Пять попыток ввода на один код. */
    public static final int MAX_ATTEMPTS = 5;

    /** Step-up в Keycloak действителен 5 минут только при запуске сценария. */
    public static final Duration AUTH_TIME_MAX_AGE = Duration.ofMinutes(5);

    private IdentityVerificationPolicy() {}
}
