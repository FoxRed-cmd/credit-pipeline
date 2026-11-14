package ru.vivt.creditpipeline.applications.api.error;

/**
 * Срок действия одобрения (14 дней) истёк: подписание и отказ недоступны.
 * API отвечает {@code 409 /errors/offer-expired}.
 */
public class OfferExpiredException extends RuntimeException {

    public OfferExpiredException() {
        super("Срок действия одобрения истёк, подайте новую заявку");
    }
}
