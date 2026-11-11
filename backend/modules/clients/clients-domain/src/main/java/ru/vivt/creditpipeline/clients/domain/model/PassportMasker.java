package ru.vivt.creditpipeline.clients.domain.model;

/** Маска паспортных данных для чужих ответов: серия скрывается, номер остаётся. */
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
