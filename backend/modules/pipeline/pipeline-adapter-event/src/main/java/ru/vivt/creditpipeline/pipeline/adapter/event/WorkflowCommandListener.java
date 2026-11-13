package ru.vivt.creditpipeline.pipeline.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDeclinedEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationIssuedManuallyEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSignedEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.decision.api.event.OfficerDecisionAppliedEvent;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommand;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommandType;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.WorkflowCommands;

/**
 * Превращает внешние события конвейера в команды outbox. Слушатель синхронный и работает в
 * транзакции издателя, поэтому команда коммитится вместе со сменой статуса.
 *
 * <p>Системные {@code DocumentsRequestedEvent} и {@code ScoringRequestedEvent} сюда
 * намеренно не подписаны: иначе воркфлоу будил бы сам себя (ADR 0018).
 */
@Component
public class WorkflowCommandListener {

    private final WorkflowCommands commands;

    public WorkflowCommandListener(WorkflowCommands commands) {
        this.commands = commands;
    }

    @EventListener
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        enqueue(event.applicationId(), WorkflowCommandType.SUBMITTED);
    }

    @EventListener
    public void onApplicationSigned(ApplicationSignedEvent event) {
        enqueue(event.applicationId(), WorkflowCommandType.SIGN);
    }

    @EventListener
    public void onApplicationDeclined(ApplicationDeclinedEvent event) {
        enqueue(event.applicationId(), WorkflowCommandType.DECLINE);
    }

    @EventListener
    public void onOfficerDecisionApplied(OfficerDecisionAppliedEvent event) {
        enqueue(event.applicationId(), WorkflowCommandType.OFFICER_DECISION);
    }

    @EventListener
    public void onApplicationIssuedManually(ApplicationIssuedManuallyEvent event) {
        enqueue(event.applicationId(), WorkflowCommandType.ISSUE_MANUALLY);
    }

    private void enqueue(long applicationId, WorkflowCommandType type) {
        commands.enqueue(WorkflowCommand.of(applicationId, type));
    }
}
