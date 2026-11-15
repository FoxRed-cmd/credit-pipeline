package ru.vivt.creditpipeline.notifications.adapter.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDecisionMadeEvent;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;

/**
 * Финальное решение по заявке — отдельное клиентское письмо {@code DECISION_MADE}. Смена
 * статуса больше не дублирует его: для {@code APPROVED}/{@code REJECTED} клиенту пишет
 * только этот слушатель. Специалисты по-прежнему получают {@code STATUS_CHANGED}.
 */
@Component
public class DecisionMadeListener {

    private final ClientNotifier notifications;

    public DecisionMadeListener(ClientNotifier notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onDecisionMade(ApplicationDecisionMadeEvent event) {
        notifications.notify(
                event.clientId(), event.applicationId(), NotificationType.DECISION_MADE, subject(event), body(event));
    }

    private static String subject(ApplicationDecisionMadeEvent event) {
        return event.approved()
                ? "Заявка %s одобрена".formatted(event.number())
                : "Решение по заявке %s".formatted(event.number());
    }

    private static String body(ApplicationDecisionMadeEvent event) {
        if (event.approved()) {
            return "Банк одобрил заявку %s. Договор доступен в карточке заявки.".formatted(event.number());
        }
        // Автоматический отказ опирается на правила политики (балл, ПДН, лимиты) —
        // клиенту эти формулировки не пересылаются.
        if (event.automatic() || event.reason() == null || event.reason().isBlank()) {
            return "Банк отказал по заявке %s. Подробности — в карточке заявки.".formatted(event.number());
        }
        return "Банк отказал по заявке %s. Причина: %s.".formatted(event.number(), event.reason());
    }
}
