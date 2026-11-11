package ru.vivt.creditpipeline.applications.usecase.validation;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.domain.model.EmploymentType;
import ru.vivt.creditpipeline.applications.usecase.command.UpsertBorrowerProfileCommand;

/** Проверяет анкету заёмщика по ограничениям спеки 03 §3.1 и 02 §2.5. */
@Component
public final class BorrowerProfileRequestValidator {

    private final Clock clock;

    public BorrowerProfileRequestValidator(Clock clock) {
        this.clock = clock;
    }

    public Map<String, String> validate(UpsertBorrowerProfileCommand command) {
        Map<String, String> errors = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(clock);

        if (command.monthlyIncome() == null) {
            errors.put("monthlyIncome", "Укажите месячный доход");
        } else if (command.monthlyIncome() <= 0) {
            errors.put("monthlyIncome", "Доход должен быть больше 0");
        }
        if (command.incomeConfirmation() == null) {
            errors.put("incomeConfirmation", "Укажите способ подтверждения дохода");
        }
        EmploymentType employmentType = command.employmentType();
        if (employmentType == null) {
            errors.put("employmentType", "Укажите тип занятости");
        } else if (employmentType != EmploymentType.UNEMPLOYED) {
            LocalDate start = command.employmentStartDate();
            if (start == null) {
                errors.put("employmentStartDate", "Укажите дату начала занятости");
            } else if (start.isAfter(today)) {
                errors.put("employmentStartDate", "Дата начала занятости не может быть в будущем");
            }
        }
        if (command.existingMonthlyPayments() == null) {
            errors.put("existingMonthlyPayments", "Укажите существующие платежи (0, если их нет)");
        } else if (command.existingMonthlyPayments() < 0) {
            errors.put("existingMonthlyPayments", "Существующие платежи не могут быть отрицательными");
        }
        return errors;
    }
}
