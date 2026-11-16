package ru.vivt.creditpipeline.clients.api.error;

/**
 * Профиль заблокирован после первого ручного решения специалиста (ADR 0022): ФИО, дату
 * рождения и паспорт клиент изменить не может, остаётся обращение в банк.
 */
public class ProfileLockedException extends RuntimeException {

    public ProfileLockedException() {
        super("Профиль заблокирован после проверки документов; изменения ФИО, даты рождения "
                + "и паспорта — через банк");
    }
}
