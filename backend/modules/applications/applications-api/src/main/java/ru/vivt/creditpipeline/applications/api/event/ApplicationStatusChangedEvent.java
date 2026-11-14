package ru.vivt.creditpipeline.applications.api.event;

import java.time.OffsetDateTime;

/**
 * Статус заявки изменился. Публикуется в транзакции перехода, а слушатели обрабатывают
 * его после коммита: уведомления и сообщение в сокет не должны опережать состояние БД.
 *
 * <p>{@code clientId} — профиль клиента, а не учётная запись: получателя уведомления
 * слушатель находит через справочник клиентов.
 */
public record ApplicationStatusChangedEvent(
        long applicationId, long clientId, String number, String status, OffsetDateTime changedAt) {}
