package ru.vivt.creditpipeline.pipeline.adapter.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDeclinedEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationIssuedManuallyEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSignedEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.decision.api.event.OfficerDecisionAppliedEvent;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommand;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommandType;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.WorkflowCommands;

/** Каждое внешнее событие превращается в команду своего типа; системные события не подписаны. */
class WorkflowCommandListenerTest {

    private final WorkflowCommands commands = mock(WorkflowCommands.class);
    private final WorkflowCommandListener listener = new WorkflowCommandListener(commands);

    @Test
    void submittedEventEnqueuesSubmittedCommand() {
        listener.onApplicationSubmitted(new ApplicationSubmittedEvent(7));

        verify(commands).enqueue(WorkflowCommand.of(7, WorkflowCommandType.SUBMITTED));
    }

    @Test
    void signedEventEnqueuesSignCommand() {
        listener.onApplicationSigned(new ApplicationSignedEvent(7));

        verify(commands).enqueue(WorkflowCommand.of(7, WorkflowCommandType.SIGN));
    }

    @Test
    void declinedEventEnqueuesDeclineCommand() {
        listener.onApplicationDeclined(new ApplicationDeclinedEvent(7));

        verify(commands).enqueue(WorkflowCommand.of(7, WorkflowCommandType.DECLINE));
    }

    @Test
    void officerDecisionEventEnqueuesOfficerDecisionCommand() {
        listener.onOfficerDecisionApplied(new OfficerDecisionAppliedEvent(7));

        verify(commands).enqueue(WorkflowCommand.of(7, WorkflowCommandType.OFFICER_DECISION));
    }

    @Test
    void issuedManuallyEventEnqueuesIssueManuallyCommand() {
        listener.onApplicationIssuedManually(new ApplicationIssuedManuallyEvent(7));

        verify(commands).enqueue(WorkflowCommand.of(7, WorkflowCommandType.ISSUE_MANUALLY));
    }
}
