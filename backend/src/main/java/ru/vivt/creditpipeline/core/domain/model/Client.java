package ru.vivt.creditpipeline.core.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Профиль клиента — физического лица. */
public record Client(
        Long id,
        User user,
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
                user,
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
