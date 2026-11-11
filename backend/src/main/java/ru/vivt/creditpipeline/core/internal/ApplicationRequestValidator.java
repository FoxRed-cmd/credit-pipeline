package ru.vivt.creditpipeline.core.internal;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;

/** Проверяет условия черновика заявки (спека 03 §3.1). */
@Component
final class ApplicationRequestValidator {

    private static final double MAX_AMOUNT = 5_000_000;

    Map<String, String> validate(CreateApplicationRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (request.getAmount() == null) {
            errors.put("amount", "Укажите сумму");
        } else if (request.getAmount() <= 0 || request.getAmount() > MAX_AMOUNT) {
            errors.put("amount", "Сумма должна быть больше 0 и не больше 5 000 000");
        }

        if (request.getTermMonths() == null) {
            errors.put("termMonths", "Укажите срок");
        } else if (request.getTermMonths() < 6 || request.getTermMonths() > 84) {
            errors.put("termMonths", "Срок — от 6 до 84 месяцев");
        }

        String purpose =
                request.getPurpose() == null ? "" : request.getPurpose().trim();
        if (purpose.length() < 5 || purpose.length() > 255) {
            errors.put("purpose", "Цель — от 5 до 255 символов");
        }

        return errors;
    }
}
