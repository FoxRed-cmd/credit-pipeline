package ru.vivt.creditpipeline.accounts.usecase.validation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import ru.vivt.creditpipeline.accounts.domain.model.EmailChangePolicy;

/**
 * Проверка нового адреса почты в стиле {@code ProfileRequestValidator}: пустая карта — адрес
 * годен, иначе ошибки полей для {@code 400 /errors/validation-failed}. Проверка формата не
 * заменяет проверку занятости: за неё отвечает сценарий и отвечает {@code 409}.
 */
public final class EmailAddressValidator {

    private static final Pattern ADDRESS =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");

    public Map<String, String> validate(String email) {
        Map<String, String> errors = new LinkedHashMap<>();
        String value = email == null ? "" : email.trim();
        if (value.isEmpty()) {
            errors.put("newEmail", "Укажите почту");
            return errors;
        }
        if (value.length() > EmailChangePolicy.MAX_EMAIL_LENGTH) {
            errors.put("newEmail", "Не длиннее %d символов".formatted(EmailChangePolicy.MAX_EMAIL_LENGTH));
            return errors;
        }
        if (!ADDRESS.matcher(value).matches()) {
            errors.put("newEmail", "Почта в формате name@example.com");
        }
        return errors;
    }

    /** Приводит адрес к тому виду, в котором он хранится: без пробелов и в нижнем регистре. */
    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
