package ru.vivt.creditpipeline.identity.api.error;

/** Неверный одноразовый код; API отвечает {@code 400 /errors/otp-invalid}. */
public class OtpInvalidException extends RuntimeException {

    private final int attemptsLeft;

    public OtpInvalidException(int attemptsLeft) {
        super(
                attemptsLeft > 0
                        ? "Неверный код, осталось попыток: " + attemptsLeft
                        : "Код недействителен, запросите новый");
        this.attemptsLeft = attemptsLeft;
    }

    public int attemptsLeft() {
        return attemptsLeft;
    }
}
