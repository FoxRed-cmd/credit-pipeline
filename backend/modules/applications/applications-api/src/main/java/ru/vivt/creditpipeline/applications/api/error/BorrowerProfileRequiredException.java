package ru.vivt.creditpipeline.applications.api.error;

/**
 * Отправка заявки без анкеты заёмщика запрещена: скоринг и ПДН считать не на чем.
 * API отвечает {@code 409 /errors/borrower-profile-required}.
 */
public class BorrowerProfileRequiredException extends RuntimeException {

    public BorrowerProfileRequiredException() {
        super("Заполните анкету заёмщика, чтобы отправить заявку");
    }
}
