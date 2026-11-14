package ru.vivt.creditpipeline.decision.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDecisionFlow;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;
import ru.vivt.creditpipeline.scoring.api.port.ScoringOutcomeRecorder;
import ru.vivt.creditpipeline.scoring.api.port.ScoringRunsView;

class AutomaticDecisionServiceTest {

    private final ApplicationScoringView applications = mock(ApplicationScoringView.class);
    private final ScoringRunsView scoringRuns = mock(ScoringRunsView.class);
    private final ClientDirectory clients = mock(ClientDirectory.class);
    private final CreditDecisionRepository decisions = mock(CreditDecisionRepository.class);
    private final ApplicationDecisionFlow applicationFlow = mock(ApplicationDecisionFlow.class);
    private final ScoringOutcomeRecorder scoringOutcomes = mock(ScoringOutcomeRecorder.class);
    private final AuditRecorder audit = mock(AuditRecorder.class);
    private final AutomaticDecisionService service = new AutomaticDecisionService(
            applications,
            scoringRuns,
            clients,
            decisions,
            applicationFlow,
            scoringOutcomes,
            audit,
            Clock.fixed(Instant.parse("2026-11-14T00:00:00Z"), ZoneOffset.UTC));

    @ParameterizedTest
    @CsvSource({"APPROVED, APPROVED", "REJECTED, REJECTED", "UNDER_REVIEW, UNDER_REVIEW"})
    void repeatedApplyReturnsCommittedStateWithoutSecondTransition(String status, DecisionResult expected) {
        when(applications.findById(1))
                .thenReturn(Optional.of(new ApplicationFacts(
                        1, 10, BigDecimal.TEN, 12, status, null, OffsetDateTime.parse("2026-11-14T00:00:00Z"))));

        assertThat(service.apply(1)).isEqualTo(expected);

        verifyNoInteractions(scoringRuns, clients, decisions, applicationFlow, audit);
    }
}
