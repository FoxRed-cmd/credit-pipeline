package ru.vivt.creditpipeline.applications.usecase.command;

import java.time.LocalDate;
import ru.vivt.creditpipeline.applications.domain.model.EmploymentType;
import ru.vivt.creditpipeline.applications.domain.model.IncomeConfirmation;

/** Данные анкеты заёмщика. */
public record UpsertBorrowerProfileCommand(
        Double monthlyIncome,
        IncomeConfirmation incomeConfirmation,
        EmploymentType employmentType,
        LocalDate employmentStartDate,
        Double existingMonthlyPayments) {}
