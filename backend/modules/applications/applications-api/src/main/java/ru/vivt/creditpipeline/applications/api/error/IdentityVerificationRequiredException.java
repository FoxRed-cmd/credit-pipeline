package ru.vivt.creditpipeline.applications.api.error;

/**
 * Подписание без подтверждения личности или с истёкшим подтверждением:
 * API отвечает {@code 409 /errors/identity-verification-required}.
 */
public class IdentityVerificationRequiredException extends RuntimeException {

    public IdentityVerificationRequiredException() {
        super("Подтвердите личность, чтобы подписать договор");
    }
}
