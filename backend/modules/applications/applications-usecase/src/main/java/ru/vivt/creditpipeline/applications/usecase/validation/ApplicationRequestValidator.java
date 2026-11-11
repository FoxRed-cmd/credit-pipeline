package ru.vivt.creditpipeline.applications.usecase.validation;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.usecase.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.applications.usecase.command.UpdateApplicationCommand;

/** Проверяет условия черновика заявки (спека 03 §3.1). */
@Component
public final class ApplicationRequestValidator {

    private static final double MAX_AMOUNT = 5_000_000;

    public Map<String, String> validate(CreateApplicationCommand command) {
        return validate(command.amount(), command.termMonths(), command.purpose());
    }

    public Map<String, String> validate(UpdateApplicationCommand command) {
        return validate(command.amount(), command.termMonths(), command.purpose());
    }

    private Map<String, String> validate(Double amount, Integer termMonths, String purpose) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (amount == null) {
            errors.put("amount", "Укажите сумму");
        } else if (amount <= 0 || amount > MAX_AMOUNT) {
            errors.put("amount", "Сумма должна быть больше 0 и не больше 5 000 000");
        }
        if (termMonths == null) {
            errors.put("termMonths", "Укажите срок");
        } else if (termMonths < 6 || termMonths > 84) {
            errors.put("termMonths", "Срок — от 6 до 84 месяцев");
        }
        String normalizedPurpose = purpose == null ? "" : purpose.trim();
        if (normalizedPurpose.length() < 5 || normalizedPurpose.length() > 255) {
            errors.put("purpose", "Цель — от 5 до 255 символов");
        }
        return errors;
    }
}
