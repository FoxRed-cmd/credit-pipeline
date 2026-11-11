package ru.vivt.creditpipeline.applications.api.error;

/** Заявка не найдена или принадлежит другому клиенту: API отвечает {@code 404 /errors/not-found}. */
public class ApplicationNotFoundException extends RuntimeException {

    public ApplicationNotFoundException() {
        super("Заявка не найдена");
    }
}
