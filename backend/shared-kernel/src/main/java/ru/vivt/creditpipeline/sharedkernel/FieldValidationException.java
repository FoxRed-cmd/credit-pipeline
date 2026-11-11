package ru.vivt.creditpipeline.sharedkernel;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ошибки валидации запроса с привязкой к полям (ответ {@code /errors/validation-failed}). */
public class FieldValidationException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public FieldValidationException(Map<String, String> fieldErrors) {
        super("Запрос не прошёл валидацию");
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
