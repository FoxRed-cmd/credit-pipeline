package ru.vivt.creditpipeline.notifications.domain.model;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Задание транзакционного письма в outbox: получатель, шаблон и переменные шаблона. Живёт
 * отдельно от {@code notification_deliveries}, потому что письмо не должно появляться в
 * списке «Уведомления» (ADR 0023). Состояния и политика повторов — общие с доставками
 * уведомлений (ADR 0011).
 */
public record TransactionalEmail(
        Long id,
        String recipient,
        TransactionalEmailTemplate template,
        Map<String, String> parameters,
        DeliveryStatus status,
        int attempts,
        OffsetDateTime nextAttemptAt,
        String lastError,
        OffsetDateTime sentAt,
        OffsetDateTime createdAt) {

    /** Новое задание: первая попытка назначена на момент создания. */
    public static TransactionalEmail pending(
            String recipient,
            TransactionalEmailTemplate template,
            Map<String, String> parameters,
            OffsetDateTime createdAt) {
        return new TransactionalEmail(
                null,
                recipient,
                template,
                Map.copyOf(parameters),
                DeliveryStatus.PENDING,
                0,
                createdAt,
                null,
                null,
                createdAt);
    }
}
