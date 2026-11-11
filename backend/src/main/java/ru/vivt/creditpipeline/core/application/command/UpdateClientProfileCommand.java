package ru.vivt.creditpipeline.core.application.command;

import java.time.LocalDate;

/** Данные профиля клиента из запроса. */
public record UpdateClientProfileCommand(
        String lastName,
        String firstName,
        String middleName,
        LocalDate birthDate,
        String phone,
        String passportSeries,
        String passportNumber) {}
