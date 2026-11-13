package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.config.WorkflowRelayProperties;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommandType;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.CommandSender;

/**
 * Поведение релея на швах: команда, закоммиченная без отправки, доедет позже; ошибка
 * возвращает её с backoff; после N попыток — {@code DEAD}; порядок команд одной заявки не
 * нарушается.
 */
class WorkflowCommandDispatcherTest {

    private static final OffsetDateTime NOW =
            OffsetDateTime.ofInstant(Instant.parse("2026-11-14T00:00:00Z"), ZoneOffset.UTC);

    private WorkflowCommandQueue queue;
    private CommandSender sender;
    private WorkflowCommandDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        queue = mock(WorkflowCommandQueue.class);
        sender = mock(CommandSender.class);
        dispatcher = new WorkflowCommandDispatcher(
                queue,
                sender,
                new WorkflowRelayProperties(50, 5, Duration.ofSeconds(2), Duration.ofMinutes(1)),
                Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
    }

    @Test
    void resendsCommandCommittedButNotSent() {
        when(queue.lockDueBatch(NOW, 50)).thenReturn(List.of(command(10, 7, WorkflowCommandType.SUBMITTED, 0)));

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isEqualTo(1);
        verify(sender).signalWithStart(new ApplicationWorkflowInput(7), WorkflowCommandType.SUBMITTED.signal());
        verify(queue).markSent(10, NOW);
        verify(queue, never()).reschedule(anyLong(), anyInt(), any(), anyString());
        verify(queue, never()).markDead(anyLong(), anyInt(), anyString());
    }

    @Test
    void failedSendIsRescheduledWithExponentialBackoff() {
        when(queue.lockDueBatch(NOW, 50)).thenReturn(List.of(command(10, 7, WorkflowCommandType.SIGN, 1)));
        org.mockito.Mockito.doThrow(new IllegalStateException("Temporal недоступен"))
                .when(sender)
                .signalWithStart(eq(new ApplicationWorkflowInput(7)), eq(WorkflowCommandType.SIGN.signal()));

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isZero();
        verify(queue).reschedule(eq(10L), eq(2), eq(NOW.plusSeconds(4)), contains("Temporal недоступен"));
        verify(queue, never()).markSent(anyLong(), any());
        verify(queue, never()).markDead(anyLong(), anyInt(), anyString());
    }

    @Test
    void commandBecomesDeadAfterMaxAttempts() {
        when(queue.lockDueBatch(NOW, 50)).thenReturn(List.of(command(10, 7, WorkflowCommandType.SIGN, 4)));
        org.mockito.Mockito.doThrow(new IllegalStateException("Temporal недоступен"))
                .when(sender)
                .signalWithStart(any(), anyString());

        dispatcher.dispatchBatch();

        verify(queue).markDead(eq(10L), eq(5), contains("Temporal недоступен"));
        verify(queue, never()).reschedule(anyLong(), anyInt(), any(), anyString());
        verify(queue, never()).markSent(anyLong(), any());
    }

    @Test
    void sendThatWasNotMarkedIsDeliveredAgain() {
        when(queue.lockDueBatch(NOW, 50)).thenReturn(List.of(command(10, 7, WorkflowCommandType.SIGN, 0)));
        org.mockito.Mockito.doThrow(new IllegalStateException("коммит не удался"))
                .doNothing()
                .when(queue)
                .markSent(eq(10L), any(OffsetDateTime.class));

        assertThatThrownBy(() -> dispatcher.dispatchBatch()).isInstanceOf(IllegalStateException.class);

        assertThat(dispatcher.dispatchBatch()).isEqualTo(1);
        verify(sender, times(2)).signalWithStart(new ApplicationWorkflowInput(7), WorkflowCommandType.SIGN.signal());
        verify(queue, times(2)).markSent(10, NOW);
    }

    @Test
    void laterCommandOfSameApplicationWaitsWhenEarlierOneFails() {
        when(queue.lockDueBatch(NOW, 50))
                .thenReturn(List.of(
                        command(10, 7, WorkflowCommandType.SIGN, 0),
                        command(11, 7, WorkflowCommandType.DECLINE, 0),
                        command(12, 8, WorkflowCommandType.SIGN, 0)));
        org.mockito.Mockito.doThrow(new IllegalStateException("Temporal недоступен"))
                .when(sender)
                .signalWithStart(new ApplicationWorkflowInput(7), WorkflowCommandType.SIGN.signal());

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isEqualTo(1);
        verify(sender).signalWithStart(new ApplicationWorkflowInput(7), WorkflowCommandType.SIGN.signal());
        verify(sender, never()).signalWithStart(new ApplicationWorkflowInput(7), WorkflowCommandType.DECLINE.signal());
        verify(sender).signalWithStart(new ApplicationWorkflowInput(8), WorkflowCommandType.SIGN.signal());
        verify(queue).markSent(12, NOW);
        verify(queue).reschedule(eq(10L), eq(1), any(), anyString());
    }

    @Test
    void successfulSignalForKnownCommandTypeUsesItsSignal() {
        when(queue.lockDueBatch(NOW, 50)).thenReturn(List.of(command(10, 7, WorkflowCommandType.OFFICER_DECISION, 0)));

        dispatcher.dispatchBatch();

        verify(sender).signalWithStart(new ApplicationWorkflowInput(7), WorkflowCommandType.OFFICER_DECISION.signal());
        verify(queue).markSent(10, NOW);
        verifyNoMoreInteractions(sender);
    }

    private static DueWorkflowCommand command(long id, long applicationId, WorkflowCommandType type, int attempts) {
        return new DueWorkflowCommand(id, applicationId, type, attempts);
    }
}
