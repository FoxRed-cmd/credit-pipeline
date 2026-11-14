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
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.decision.api.port.ApplyAutomaticDecision;
import ru.vivt.creditpipeline.documents.usecase.port.in.CheckDocumentPackage;
import ru.vivt.creditpipeline.scoring.api.port.RunScoring;

/**
 * Гонка таймера с подписью или отказом: активность не должна выглядеть техническим сбоем,
 * поэтому после {@code OptimisticLockingFailureException} она перечитывает состояние и
 * повторяет разрешение один раз (ADR 0018 §4, тикет 25).
 */
class PipelineActivitiesAdapterTest {

    private final ResolveApproval resolve = mock(ResolveApproval.class);

    private final PipelineActivitiesAdapter adapter = new PipelineActivitiesAdapter(
            mock(CheckDocumentPackage.class), mock(RunScoring.class), mock(ApplyAutomaticDecision.class), resolve);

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
}
