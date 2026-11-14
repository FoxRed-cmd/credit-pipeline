package ru.vivt.creditpipeline.notifications.usecase.error;

/** Доставка не найдена: админский API отвечает {@code 404 /errors/not-found}. */
public class DeliveryNotFoundException extends RuntimeException {

    public DeliveryNotFoundException() {
        super("Доставка не найдена");
    }
}
