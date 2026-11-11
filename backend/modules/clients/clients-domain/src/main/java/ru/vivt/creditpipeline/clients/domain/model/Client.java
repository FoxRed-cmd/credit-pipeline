package ru.vivt.creditpipeline.clients.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Профиль клиента — физического лица. Ссылка на учётную запись хранится идентификатором:
 * учётные записи принадлежат соседнему модулю, и профиль не тянет его модель.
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
        OffsetDateTime documentsVerifiedAt) {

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
                documentsVerifiedAt);
    }
}
