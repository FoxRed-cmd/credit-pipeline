package ru.vivt.creditpipeline.documents.domain.model;

import java.time.LocalDate;

/**
 * Поля паспорта, прочитанные со скана. Значение {@code null} означает «не прочитано»:
 * пустые и сомнительные поля не додумываются, клиент заполняет их сам (тикет 10).
 *
 * <p>{@link #confident()} — все обязательные поля профиля найдены: фамилия, имя, дата
 * рождения, серия и номер. Отчество необязательно и в уверенность не входит.
 */
public record RecognizedPassport(
        String lastName,
        String firstName,
        String middleName,
        LocalDate birthDate,
        String passportSeries,
        String passportNumber) {

    public static final RecognizedPassport EMPTY = new RecognizedPassport(null, null, null, null, null, null);

    public boolean confident() {
        return lastName != null
                && firstName != null
                && birthDate != null
                && passportSeries != null
                && passportNumber != null;
    }

    public boolean isEmpty() {
        return lastName == null
                && firstName == null
                && middleName == null
                && birthDate == null
                && passportSeries == null
                && passportNumber == null;
    }
}
