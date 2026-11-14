package ru.vivt.creditpipeline.config.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.api.model.EscalationOutcome;
import ru.vivt.creditpipeline.applications.api.port.ApplicationEscalation;
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.decision.api.port.ApplyAutomaticDecision;
import ru.vivt.creditpipeline.documents.usecase.port.in.CheckDocumentPackage;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;
import ru.vivt.creditpipeline.scoring.api.port.RunScoring;

/**
 * Граница активностей: конфликт версий разрешается перечитыванием и одним повтором, чтобы
 * гонка с ручным действием не превращалась в технический сбой шага и эскалацию.
 */
class PipelineActivitiesAdapterTest {

    private final CheckDocumentPackage checkDocumentPackage = mock(CheckDocumentPackage.class);
    private final RunScoring runScoring = mock(RunScoring.class);
    private final ApplyAutomaticDecision applyDecision = mock(ApplyAutomaticDecision.class);
    private final ResolveApproval resolve = mock(ResolveApproval.class);
    private final ApplicationEscalation escalation = mock(ApplicationEscalation.class);
    private final PipelineActivitiesAdapter adapter =
            new PipelineActivitiesAdapter(checkDocumentPackage, runScoring, applyDecision, resolve, escalation);

    @Test
    void advanceApprovalRereadsStateAfterConcurrentTransition() {
        when(resolve.resolve(7L))
                .thenThrow(new OptimisticLockingFailureException("Строка изменена параллельно"))
                .thenReturn(ApprovalState.CANCELLED);

        assertThat(adapter.advanceApproval(7L)).isEqualTo(ApprovalState.CANCELLED);

        verify(resolve, times(2)).resolve(7L);
    }

    @Test
    void advanceApprovalDoesNotHideRepeatedConflict() {
        when(resolve.resolve(7L)).thenThrow(new OptimisticLockingFailureException("Строка изменена параллельно"));

        assertThatThrownBy(() -> adapter.advanceApproval(7L)).isInstanceOf(OptimisticLockingFailureException.class);

        // Повтор разрешён политикой ретраев активности, а не бесконечным циклом здесь.
        verify(resolve, times(2)).resolve(7L);
    }

    @Test
    void optimisticLockConflictIsRetriedOnceAndReturnsTheSecondResult() {
        when(runScoring.run(1L))
                .thenThrow(new OptimisticLockingFailureException("version 3"))
                .thenReturn(ScoringStepResult.CALCULATED);

        assertThat(adapter.runScoring(1L)).isEqualTo(ScoringStepResult.CALCULATED);

        verify(runScoring, times(2)).run(1L);
    }

    @Test
    void repeatedOptimisticLockConflictPropagatesAfterTheSingleRetry() {
        when(runScoring.run(2L)).thenThrow(new OptimisticLockingFailureException("version 4"));

        assertThatThrownBy(() -> adapter.runScoring(2L)).isInstanceOf(OptimisticLockingFailureException.class);

        verify(runScoring, times(2)).run(2L);
    }

    @Test
    void escalationDelegatesToTheApplicationsPortAndReturnsTheOutcome() {
        when(escalation.escalate(3L, "runScoring")).thenReturn(EscalationOutcome.ALREADY_ESCALATED);

        assertThat(adapter.escalate(3L, "runScoring")).isEqualTo(EscalationOutcome.ALREADY_ESCALATED);

        verify(escalation).escalate(3L, "runScoring");
    }
}
