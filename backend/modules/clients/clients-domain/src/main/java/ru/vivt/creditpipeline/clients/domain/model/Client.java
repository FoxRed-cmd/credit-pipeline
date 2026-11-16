package ru.vivt.creditpipeline.clients.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Профиль клиента — физического лица. Ссылка на учётную запись хранится идентификатором:
 * учётные записи принадлежат соседнему модулю, и профиль не тянет его модель.
 *
 * <p>{@code profileLockedAt} — замок профиля (ADR 0022): после первого ручного решения
 * специалиста ФИО, дата рождения и паспорт клиентом не меняются. Отметка не зависит от
 * {@code documentsVerifiedAt}.
 */
public record Client(
        Long id,
        Long userId,
        String lastName,
        String firstName,
        String middleName,
        LocalDate birthDate,
        String phone,
        String passportSeries,
        String passportNumber,
        OffsetDateTime documentsVerifiedAt,
        OffsetDateTime profileLockedAt) {

    public String fullName() {
        StringBuilder name = new StringBuilder(lastName).append(' ').append(firstName);
        if (middleName != null && !middleName.isBlank()) {
            name.append(' ').append(middleName);
        }
        return name.toString();
    }

    public Client withProfile(
            String newLastName,
            String newFirstName,
            String newMiddleName,
            LocalDate newBirthDate,
            String newPhone,
            String newPassportSeries,
            String newPassportNumber) {
        return new Client(
                id,
                userId,
                newLastName,
                newFirstName,
                newMiddleName,
                newBirthDate,
                newPhone,
                newPassportSeries,
                newPassportNumber,
                documentsVerifiedAt,
                profileLockedAt);
    }
}
