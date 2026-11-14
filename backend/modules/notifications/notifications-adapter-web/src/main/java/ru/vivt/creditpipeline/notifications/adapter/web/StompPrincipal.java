package ru.vivt.creditpipeline.notifications.adapter.web;

import java.security.Principal;

/**
 * Аутентифицированный участник STOMP-сеанса. Имя — идентификатор учётной записи:
 * по нему Spring доставляет сообщения в {@code /user/queue/notifications}.
 */
public record StompPrincipal(long userId, String role) implements Principal {

    @Override
    public String getName() {
        return Long.toString(userId);
    }
}
