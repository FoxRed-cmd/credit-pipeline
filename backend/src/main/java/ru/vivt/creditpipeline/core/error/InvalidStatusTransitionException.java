package ru.vivt.creditpipeline.core.error;

/**
 * Переход {@code ApplicationStatus × ApplicationEvent} не разрешён для текущей роли.
 * API отвечает {@code 409 /errors/invalid-status-transition}.
 */
public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
