package ru.vivt.creditpipeline.applications.api.event;

/**
 * По заявке вынесено финальное кредитное решение — автоматически или специалистом.
 * Публикуется в транзакции перехода; клиентское письмо о решении строится после коммита.
 * {@code reason} — та же причина, что видна клиенту в карточке заявки.
 */
public record ApplicationDecisionMadeEvent(
        long applicationId, long clientId, String number, boolean approved, String reason) {}
