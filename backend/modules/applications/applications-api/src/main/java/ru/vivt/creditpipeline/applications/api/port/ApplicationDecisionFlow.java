package ru.vivt.creditpipeline.applications.api.port;

import ru.vivt.creditpipeline.applications.api.model.AutomaticDecision;

/**
 * Системные переходы из {@code SCORING} по правилам кредитной политики. Модуль заявок
 * сам проверяет допустимость перехода, пишет историю статусов и выставляет срок
 * действия одобрения; вызывающий модуль принимает само решение.
 */
public interface ApplicationDecisionFlow {

    /**
     * Переводит заявку из {@code SCORING} в {@code APPROVED}, {@code REJECTED} или
     * {@code UNDER_REVIEW}. {@code reason} попадает в историю статусов.
     */
    void applyAutomaticDecision(long applicationId, AutomaticDecision decision, String reason);
}
