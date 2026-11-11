package ru.vivt.creditpipeline.core.api;

/**
 * Событие «заявка находится в {@code SUBMITTED} и готова к автопроверке пакета»:
 * публикуется после первой отправки и после повторной отправки (resubmit).
 */
public record ApplicationSubmittedEvent(long applicationId) {}
