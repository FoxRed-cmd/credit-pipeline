package ru.vivt.creditpipeline.decision.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.event.ApplicationApprovedEvent;
import ru.vivt.creditpipeline.decision.usecase.port.in.EnsureContract;

/**
 * Договор создаётся в транзакции перехода в {@code APPROVED}. Сейчас событие публикует
 * автоматическое одобрение; ручное решение специалиста (тикет 10) пойдёт тем же путём.
 * Повторная доставка не создаёт второй договор — {@link EnsureContract} идемпотентен по
 * {@code application_id}.
 */
@Component
public class ApplicationApprovedListener {

    private final EnsureContract contracts;

    public ApplicationApprovedListener(EnsureContract contracts) {
        this.contracts = contracts;
    }

    @EventListener
    public void onApplicationApproved(ApplicationApprovedEvent event) {
        contracts.ensure(event.applicationId());
    }
}
