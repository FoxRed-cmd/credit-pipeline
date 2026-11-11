package ru.vivt.creditpipeline.core.internal.validation;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.EmploymentType;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;

/** Проверяет анкету заёмщика по ограничениям спеки 03 §3.1 и 02 §2.5. */
@Component
public final class BorrowerProfileRequestValidator {

    private final Clock clock;

    public BorrowerProfileRequestValidator(Clock clock) {
        this.clock = clock;
    }

    public Map<String, String> validate(UpsertBorrowerProfileRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(clock);

        if (request.getMonthlyIncome() == null) {
            errors.put("monthlyIncome", "Укажите месячный доход");
        } else if (request.getMonthlyIncome() <= 0) {
            errors.put("monthlyIncome", "Доход должен быть больше 0");
        }

        if (request.getIncomeConfirmation() == null) {
            errors.put("incomeConfirmation", "Укажите способ подтверждения дохода");
        }

        EmploymentType employmentType = request.getEmploymentType();
        if (employmentType == null) {
            errors.put("employmentType", "Укажите тип занятости");
        } else if (employmentType != EmploymentType.UNEMPLOYED) {
            LocalDate start = request.getEmploymentStartDate();
            if (start == null) {
                errors.put("employmentStartDate", "Укажите дату начала занятости");
            } else if (start.isAfter(today)) {
                errors.put("employmentStartDate", "Дата начала занятости не может быть в будущем");
            }
        }

        if (request.getExistingMonthlyPayments() == null) {
            errors.put("existingMonthlyPayments", "Укажите существующие платежи (0, если их нет)");
        } else if (request.getExistingMonthlyPayments() < 0) {
            errors.put("existingMonthlyPayments", "Существующие платежи не могут быть отрицательными");
        }

        return errors;
    }
}
