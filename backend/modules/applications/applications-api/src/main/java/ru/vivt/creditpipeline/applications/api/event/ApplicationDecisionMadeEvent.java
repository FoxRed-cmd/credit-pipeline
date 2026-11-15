package ru.vivt.creditpipeline.applications.api.event;

/**
 * По заявке вынесено финальное кредитное решение — автоматически или специалистом.
 * Публикуется в транзакции перехода; клиентское письмо о решении строится после коммита.
 * {@code reason} — внутренняя формулировка: для автоматических решений это правила политики
 * (балл, ПДН, лимиты), поэтому клиенту она не пересылается. Письмо приводит причину только
 * при {@code automatic == false}, то есть для решения специалиста.
 */
public record ApplicationDecisionMadeEvent(
        long applicationId, long clientId, String number, boolean approved, boolean automatic, String reason) {}
