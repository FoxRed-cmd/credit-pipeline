package ru.vivt.creditpipeline.scoring.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.decision.api.port.InterestRateTable;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringRun;
import ru.vivt.creditpipeline.scoring.usecase.port.out.CreditBureauClient;
import ru.vivt.creditpipeline.scoring.usecase.port.out.ScoringRunRepository;

class RunScoringServiceTest {

    private static final OffsetDateTime AT = OffsetDateTime.parse("2026-11-14T00:00:00Z");

    private final ApplicationScoringView applications = mock(ApplicationScoringView.class);
    private final ClientDirectory clients = mock(ClientDirectory.class);
    private final CreditBureauClient bureauClient = mock(CreditBureauClient.class);
    private final InterestRateTable interestRates = mock(InterestRateTable.class);
    private final ScoringRunRepository scoringRuns = mock(ScoringRunRepository.class);
    private final RunScoringService service = new RunScoringService(
            applications,
            clients,
            bureauClient,
            interestRates,
            scoringRuns,
            Clock.fixed(Instant.parse("2026-11-14T00:00:00Z"), ZoneOffset.UTC));

    @Test
    void repeatAfterCommitDoesNotCreateSecondScoringRun() {
        when(applications.findById(1))
                .thenReturn(Optional.of(new ApplicationFacts(1, 10, BigDecimal.TEN, 12, "SCORING", 700, AT)));
        when(scoringRuns.findLatest(1)).thenReturn(Optional.of(scoringRun()));

        assertThat(service.run(1)).isEqualTo(ScoringStepResult.ALREADY_CALCULATED);

        verify(scoringRuns, never()).save(any());
        verifyNoInteractions(clients, bureauClient, interestRates);
    }

    @Test
    void statusOutsideScoringIsNotApplicable() {
        when(applications.findById(1))
                .thenReturn(Optional.of(new ApplicationFacts(1, 10, BigDecimal.TEN, 12, "UNDER_REVIEW", 700, AT)));

        assertThat(service.run(1)).isEqualTo(ScoringStepResult.NOT_APPLICABLE);

        verifyNoInteractions(scoringRuns);
    }

    private static ScoringRun scoringRun() {
        return new ScoringRun(
                1L, 1, 700, BigDecimal.valueOf(30), BigDecimal.valueOf(10000), null, null, null, null, "v1", null, AT);
    }
}
