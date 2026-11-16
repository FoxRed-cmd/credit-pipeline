package ru.vivt.creditpipeline.clients.api.port;

import java.time.OffsetDateTime;

/**
 * Замок профиля клиента (ADR 0022). Его ставит специалист при любом ручном решении — и при
 * одобрении, и при отказе: с этого момента ФИО, дата рождения и паспорт неизменны.
 * Автоматический отказ документы не проверяет и замок не ставит.
 */
public interface ClientProfileLock {

    /**
     * Ставит замок, если его ещё нет; повторный вызов ничего не меняет.
     *
     * @return {@code true}, если замок поставлен этим вызовом
     */
    boolean lockProfile(long clientId, OffsetDateTime lockedAt);
}
