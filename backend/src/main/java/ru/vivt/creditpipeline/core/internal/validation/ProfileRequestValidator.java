package ru.vivt.creditpipeline.core.internal.validation;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;

/** Проверяет ограничения профиля из спеки 03 §6; клиентская валидация — только удобство. */
@Component
public final class ProfileRequestValidator {

    private static final Pattern PHONE = Pattern.compile("^\\+7\\d{10}$");
    private static final Pattern PASSPORT_SERIES = Pattern.compile("^\\d{4}$");
    private static final Pattern PASSPORT_NUMBER = Pattern.compile("^\\d{6}$");
    private static final int MIN_AGE = 18;
    private static final int MAX_AGE = 70;

    private final Clock clock;

    public ProfileRequestValidator(Clock clock) {
        this.clock = clock;
    }

    public Map<String, String> validate(ClientProfileDto request) {
        Map<String, String> errors = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(clock);

        requireText(errors, "lastName", request.getLastName(), "Укажите фамилию", 100);
        requireText(errors, "firstName", request.getFirstName(), "Укажите имя", 100);
        optionalText(errors, "middleName", request.getMiddleName(), 100);

        if (request.getBirthDate() == null) {
            errors.put("birthDate", "Укажите дату рождения");
        } else if (request.getBirthDate().isAfter(today)) {
            errors.put("birthDate", "Дата рождения не может быть в будущем");
        } else {
            int age = Period.between(request.getBirthDate(), today).getYears();
            if (age < MIN_AGE || age > MAX_AGE) {
                errors.put("birthDate", "Возраст должен быть от 18 до 70 лет");
            }
        }

        if (isBlank(request.getPhone())) {
            errors.put("phone", "Укажите телефон");
        } else if (!PHONE.matcher(request.getPhone().trim()).matches()) {
            errors.put("phone", "Телефон в формате +7XXXXXXXXXX");
        }

        if (isBlank(request.getPassportSeries())) {
            errors.put("passportSeries", "Укажите серию паспорта");
        } else if (!PASSPORT_SERIES.matcher(request.getPassportSeries().trim()).matches()) {
            errors.put("passportSeries", "Серия паспорта — 4 цифры");
        }

        if (isBlank(request.getPassportNumber())) {
            errors.put("passportNumber", "Укажите номер паспорта");
        } else if (!PASSPORT_NUMBER.matcher(request.getPassportNumber().trim()).matches()) {
            errors.put("passportNumber", "Номер паспорта — 6 цифр");
        }

        return errors;
    }

    private static void requireText(
            Map<String, String> errors, String field, String value, String message, int maxLength) {
        if (isBlank(value)) {
            errors.put(field, message);
        } else if (value.trim().length() > maxLength) {
            errors.put(field, "Не длиннее " + maxLength + " символов");
        }
    }

    private static void optionalText(Map<String, String> errors, String field, String value, int maxLength) {
        if (value != null && value.trim().length() > maxLength) {
            errors.put(field, "Не длиннее " + maxLength + " символов");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
