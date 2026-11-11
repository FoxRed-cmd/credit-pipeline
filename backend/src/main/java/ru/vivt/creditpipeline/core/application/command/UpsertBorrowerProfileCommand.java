package ru.vivt.creditpipeline.core.application.command;

import java.time.LocalDate;
import ru.vivt.creditpipeline.core.domain.model.EmploymentType;
import ru.vivt.creditpipeline.core.domain.model.IncomeConfirmation;

/** Данные анкеты заёмщика. */
public record UpsertBorrowerProfileCommand(
        Double monthlyIncome,
        IncomeConfirmation incomeConfirmation,
        EmploymentType employmentType,
        LocalDate employmentStartDate,
        Double existingMonthlyPayments) {}
