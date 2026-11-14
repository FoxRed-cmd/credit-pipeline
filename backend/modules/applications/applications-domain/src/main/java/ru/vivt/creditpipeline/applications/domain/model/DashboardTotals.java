package ru.vivt.creditpipeline.applications.domain.model;

import java.math.BigDecimal;

/**
 * Сырые суммы и счётчики для KPI дашборда. Проценты и средние значения выводятся из них
 * в домене, чтобы сценарий не повторял формулы и их можно было проверить без БД.
 *
 * @param scoreSum сумма скоринговых баллов по заявкам, где балл уже посчитан
 * @param scoredCount число заявок с баллом
 * @param submittedCount число заявок, которые хотя бы раз были поданы
 * @param issuedCount число выданных заявок
 * @param autoDecisions число автоматических кредитных решений
 * @param manualDecisions число решений, принятых специалистом
 * @param autoProcessingSeconds суммарное время автопрохождения в секундах
 * @param autoProcessingSamples число автоматических решений с известным временем прохождения
 */
public record DashboardTotals(
        BigDecimal scoreSum,
        long scoredCount,
        long submittedCount,
        long issuedCount,
        long autoDecisions,
        long manualDecisions,
        BigDecimal autoProcessingSeconds,
        long autoProcessingSamples) {}
