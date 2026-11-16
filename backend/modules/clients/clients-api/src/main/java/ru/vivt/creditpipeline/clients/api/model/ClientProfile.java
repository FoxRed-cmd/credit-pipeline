package ru.vivt.creditpipeline.clients.api.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Плоский профиль клиента для соседних модулей. Сырые паспортные поля нужны
 * {@code GET /me}, а {@code passportMasked} — карточке и реестру заявок.
 *
 * <p>{@code documentsCurrent} вычислен на момент чтения: документы проверены, не менялись
 * после проверки и проверка не старше 12 месяцев (ADR 0024). По этому признаку
 * автоодобрение решает, можно ли обойтись без специалиста.
 */
public record ClientProfile(
        Long id,
        Long userId,
        String email,
        String lastName,
        String firstName,
        String middleName,
        LocalDate birthDate,
        String phone,
        String passportSeries,
        String passportNumber,
        String passportMasked,
        OffsetDateTime documentsVerifiedAt,
        OffsetDateTime documentsChangedAt,
        boolean documentsCurrent,
        OffsetDateTime profileLockedAt) {

    public String fullName() {
        StringBuilder name = new StringBuilder(lastName).append(' ').append(firstName);
        if (middleName != null && !middleName.isBlank()) {
            name.append(' ').append(middleName);
        }
        return name.toString();
    }
}
