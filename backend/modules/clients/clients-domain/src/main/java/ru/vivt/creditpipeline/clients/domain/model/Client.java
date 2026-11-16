package ru.vivt.creditpipeline.clients.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.clients.domain.service.DocumentSetCurrency;

/**
 * Профиль клиента — физического лица. Ссылка на учётную запись хранится идентификатором:
 * учётные записи принадлежат соседнему модулю, и профиль не тянет его модель.
 *
 * <p>{@code documentsVerifiedAt} — когда специалист проверил набор документов,
 * {@code documentsChangedAt} — когда клиент менял набор после этого (ADR 0024). Проверка
 * актуальна, пока набор не менялся и прошло не больше 12 месяцев.
 *
 * <p>{@code profileLockedAt} — замок профиля (ADR 0022): после первого ручного решения
 * специалиста ФИО, дата рождения и паспорт клиентом не меняются. Отметка не зависит от
 * проверки документов и сбросом проверки не снимается. У профилей, проверенных до появления
 * отдельной отметки ({@code V2001}), замок выводится из {@code documentsVerifiedAt}: замок
 * наступает именно в момент первой проверки документов.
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
        OffsetDateTime documentsChangedAt,
        OffsetDateTime profileLockedAt) {

    public String fullName() {
        StringBuilder name = new StringBuilder(lastName).append(' ').append(firstName);
        if (middleName != null && !middleName.isBlank()) {
            name.append(' ').append(middleName);
        }
        return name.toString();
    }

    /** Актуальные документы: проверены, не менялись после проверки, не старше 12 месяцев. */
    public boolean documentsCurrent(OffsetDateTime now) {
        return DocumentSetCurrency.isCurrent(documentsVerifiedAt, documentsChangedAt, now);
    }

    /**
     * Действует ли замок профиля. Явная отметка появилась в {@code V2001}; у строк, проверенных
     * раньше, доказательство замка — сама проверка документов, ведь замок наступает в момент
     * первой проверки (ADR 0022).
     */
    public boolean profileLocked() {
        return profileLockedSince() != null;
    }

    /**
     * Момент замка профиля: явная отметка, а для строк до {@code V2001} — момент первой проверки
     * документов. {@code null} означает, что специалист ещё не проверял документы клиента.
     */
    public OffsetDateTime profileLockedSince() {
        return profileLockedAt != null ? profileLockedAt : documentsVerifiedAt;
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
                documentsChangedAt,
                profileLockedAt);
    }

    public Client withDocumentsVerifiedAt(OffsetDateTime verifiedAt) {
        return new Client(
                id,
                userId,
                lastName,
                firstName,
                middleName,
                birthDate,
                phone,
                passportSeries,
                passportNumber,
                verifiedAt,
                documentsChangedAt,
                profileLockedAt);
    }

    public Client withDocumentsChangedAt(OffsetDateTime changedAt) {
        return new Client(
                id,
                userId,
                lastName,
                firstName,
                middleName,
                birthDate,
                phone,
                passportSeries,
                passportNumber,
                documentsVerifiedAt,
                changedAt,
                profileLockedAt);
    }

    public Client withProfileLockedAt(OffsetDateTime lockedAt) {
        return new Client(
                id,
                userId,
                lastName,
                firstName,
                middleName,
                birthDate,
                phone,
                passportSeries,
                passportNumber,
                documentsVerifiedAt,
                documentsChangedAt,
                lockedAt);
    }
}
