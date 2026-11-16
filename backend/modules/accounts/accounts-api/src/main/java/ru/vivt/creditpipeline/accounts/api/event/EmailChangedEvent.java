package ru.vivt.creditpipeline.accounts.api.event;

/**
 * Почта изменена и подтверждена: логин в Keycloak и зеркало в базе уже переключены. На
 * прежний адрес уходит письмо «почта изменена» — иначе владелец старого ящика не узнает,
 * что вход с него больше не работает (ADR 0023).
 */
public record EmailChangedEvent(long userId, String oldEmail, String newEmail) {}
