package ru.vivt.creditpipeline.applications.api.port;

/**
 * Проверка видимости заявки по учётной записи без текущего контекста безопасности.
 * Нужна каналам, которые аутентифицируют пользователя сами, — например WebSocket:
 * подписка на {@code /topic/applications/{id}} разрешена только тому, кто увидел бы
 * эту заявку через REST.
 */
public interface ApplicationVisibility {

    /** {@code role} — имя роли из {@code accounts-api}: {@code CLIENT}, {@code OFFICER} или {@code ADMIN}. */
    boolean isVisible(long applicationId, long userId, String role);
}
