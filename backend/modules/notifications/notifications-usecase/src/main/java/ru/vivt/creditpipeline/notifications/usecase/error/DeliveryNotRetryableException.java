package ru.vivt.creditpipeline.notifications.usecase.error;

/**
 * Повтор невозможен: письмо уже отправлено или отправляется прямо сейчас. API отвечает
 * {@code 409 /errors/delivery-not-retryable}, чтобы админка не рассылала дубли.
 */
public class DeliveryNotRetryableException extends RuntimeException {

    public DeliveryNotRetryableException() {
        super("Доставка уже отправлена или отправляется — повтор не требуется");
    }
}
