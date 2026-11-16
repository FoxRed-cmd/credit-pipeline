package ru.vivt.creditpipeline.accounts.api.event;

/**
 * Запрошена смена почты: адрес ждёт подтверждения, а на него нужно отправить ссылку.
 * Событие публикуется в транзакции, которая пишет ожидание, поэтому письмо в outbox
 * попадает той же транзакцией (ADR 0011, ADR 0023). Токен передаётся только здесь.
 */
public record EmailChangeRequestedEvent(long userId, String newEmail, String token) {}
