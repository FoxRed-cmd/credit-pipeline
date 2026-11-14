package ru.vivt.creditpipeline.identity.api.error;

/**
 * Код запрошен слишком часто или попытки ввода исчерпаны:
 * API отвечает {@code 429 /errors/otp-rate-limited}.
 */
public class OtpRateLimitedException extends RuntimeException {

    public OtpRateLimitedException() {
        super("Слишком много запросов, попробуйте позже");
    }
}
