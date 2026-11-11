package ru.vivt.creditpipeline.sharedkernel;

/**
 * Сценарий запрещён для текущей роли. Намеренно не Spring-исключение: usecase не зависит от
 * Spring Security, а web-слой переводит ошибку в общий ответ 403.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
