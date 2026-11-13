/**
 * Таблица {@code pipeline.workflow_commands}, релей и шедуллер команд. Outbox пишется в
 * транзакции издателя события, а отправляется отдельно с повторами (ADR 0018, тикет 22).
 */
package ru.vivt.creditpipeline.pipeline.adapter.persistence;
