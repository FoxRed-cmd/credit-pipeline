package ru.vivt.creditpipeline.core.internal.util;

/**
 * Маска паспортных данных для чужих ответов: серия скрывается, номер остаётся.
 *
 * <p>Владелец профиля и кредитный специалист видят полные данные; в карточке заявки
 * клиент показывается как {@code **** 123456}.
 */
public final class PassportMasker {

    private static final String HIDDEN_SERIES = "****";

    public static String mask(String passportNumber) {
        if (passportNumber == null || passportNumber.isBlank()) {
            return HIDDEN_SERIES;
        }
        return HIDDEN_SERIES + " " + passportNumber;
    }

    private PassportMasker() {}
}
