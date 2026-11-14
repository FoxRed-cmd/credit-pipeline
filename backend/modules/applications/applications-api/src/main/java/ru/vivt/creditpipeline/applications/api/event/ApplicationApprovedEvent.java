package ru.vivt.creditpipeline.applications.api.event;

/**
 * Заявка одобрена — автоматически или специалистом. Событие синхронное: договор
 * формируется в той же транзакции, что и переход в {@code APPROVED}, поэтому статус и
 * договор коммитятся вместе (спека 02 §2.9).
 */
public record ApplicationApprovedEvent(long applicationId) {}
