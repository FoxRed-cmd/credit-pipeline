package ru.vivt.creditpipeline.applications.api.error;

/**
 * Переход {@code ApplicationStatus × ApplicationEvent} не разрешён для текущей роли.
 * API отвечает {@code 409 /errors/invalid-status-transition}.
 */
public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
