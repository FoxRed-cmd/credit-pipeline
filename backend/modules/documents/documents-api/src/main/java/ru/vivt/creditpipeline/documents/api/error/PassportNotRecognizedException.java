package ru.vivt.creditpipeline.documents.api.error;

/**
 * Скан паспорта не удалось распознать: API отвечает {@code 422 /errors/passport-not-recognized},
 * а не {@code 500}. Клиент заполняет поля профиля вручную.
 */
public class PassportNotRecognizedException extends RuntimeException {

    public PassportNotRecognizedException() {
        this("Не удалось распознать текст на скане паспорта");
    }

    public PassportNotRecognizedException(String message) {
        super(message);
    }
}
