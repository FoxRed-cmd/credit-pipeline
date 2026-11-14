package ru.vivt.creditpipeline.decision.usecase.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.model.AutomaticDecision;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDecisionFlow;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;
import ru.vivt.creditpipeline.decision.domain.model.DecisionInput;
import ru.vivt.creditpipeline.decision.domain.model.DecisionMode;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;
import ru.vivt.creditpipeline.decision.domain.model.PolicyDecision;
import ru.vivt.creditpipeline.decision.domain.model.Recommendation;
import ru.vivt.creditpipeline.decision.domain.service.AutoDecisionPolicy;
import ru.vivt.creditpipeline.decision.api.port.ApplyAutomaticDecision;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;
import ru.vivt.creditpipeline.scoring.api.port.ScoringOutcomeRecorder;
import ru.vivt.creditpipeline.scoring.api.port.ScoringRunsView;

/**
 * Применяет кредитную политику к последнему расчёту. Автоодобрение и автоотказ
 * сохраняются в {@code credit_decisions} с {@code mode = AUTO} и {@code decided_by = NULL};
 * передача специалисту решения не создаёт, но пишется в историю и аудит.
 */
@Service
@Transactional
public class AutomaticDecisionService implements ApplyAutomaticDecision {

    private static final int KNOWN_CLIENT_MONTHS = 12;
    private static final int DOCUMENTS_VALID_MONTHS = 12;

    private final ApplicationScoringView applications;
    private final ScoringRunsView scoringRuns;
    private final ClientDirectory clients;
    private final CreditDecisionRepository decisions;
    private final ApplicationDecisionFlow applicationFlow;
    private final ScoringOutcomeRecorder scoringOutcomes;
    private final AuditRecorder audit;
    private final Clock clock;
    private final AutoDecisionPolicy policy = new AutoDecisionPolicy();

    public AutomaticDecisionService(
            ApplicationScoringView applications,
            ScoringRunsView scoringRuns,
            ClientDirectory clients,
            CreditDecisionRepository decisions,
            ApplicationDecisionFlow applicationFlow,
            ScoringOutcomeRecorder scoringOutcomes,
            AuditRecorder audit,
            Clock clock) {
        this.applications = applications;
        this.scoringRuns = scoringRuns;
        this.clients = clients;
        this.decisions = decisions;
        this.applicationFlow = applicationFlow;
        this.scoringOutcomes = scoringOutcomes;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public DecisionResult apply(long applicationId) {
        ApplicationFacts application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        DecisionResult committed = committedDecision(application.status());
        if (committed != null) {
            return committed;
        }
        if (!"SCORING".equals(application.status())) {
            throw new IllegalStateException(
                    "Автоматическое решение недоступно в статусе %s".formatted(application.status()));
        }
        ScoringRunView scoring = scoringRuns
                .findLatest(applicationId)
                .orElseThrow(
                        () -> new IllegalStateException("У заявки %d нет расчёта скоринга".formatted(applicationId)));
        ClientProfile client = clients.findById(application.clientId())
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет клиента %d".formatted(applicationId, application.clientId())));

        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean knownClient = applications.isKnownClient(application.clientId(), now.minusMonths(KNOWN_CLIENT_MONTHS));
        boolean documentsCurrent = client.documentsVerifiedAt() != null
                && !client.documentsVerifiedAt().isBefore(now.minusMonths(DOCUMENTS_VALID_MONTHS));
        int ageAtMaturity = Period.between(
                        client.birthDate(), LocalDate.now(clock).plusMonths(application.termMonths()))
                .getYears();

        PolicyDecision result = policy.decide(new DecisionInput(
                scoring.score(),
                scoring.pdn(),
                scoring.currentDelinquency(),
                ageAtMaturity,
                knownClient,
                documentsCurrent,
                application.amount(),
                application.termMonths()));

        CreditDecision savedDecision = saveDecisionIfFinal(application, scoring, result, now);
        scoringOutcomes.record(scoring.id(), result.recommendation().name(), result.reason());
        applicationFlow.applyAutomaticDecision(
                applicationId, toApplicationDecision(result.recommendation()), result.reason());
        audit.record(new AuditEntry(
                null,
                AuditAction.DECISION,
                "CreditApplication",
                applicationId,
                details(result, scoring, knownClient, documentsCurrent, savedDecision)));
        return decisionResult(applications
                .findById(applicationId)
                .orElseThrow(ApplicationNotFoundException::new)
                .status());
    }

    /** Уже принятое решение по заявке: повтор активности возвращает его, а не пересчитывает. */
    private static DecisionResult committedDecision(String status) {
        return switch (status) {
            case "APPROVED" -> DecisionResult.APPROVED;
            case "REJECTED" -> DecisionResult.REJECTED;
            case "UNDER_REVIEW" -> DecisionResult.UNDER_REVIEW;
            default -> null;
        };
    }

    private static DecisionResult decisionResult(String status) {
        DecisionResult result = committedDecision(status);
        if (result == null) {
            throw new IllegalStateException("Неожиданный статус после решения: " + status);
        }
        return result;
    }

    private CreditDecision saveDecisionIfFinal(
            ApplicationFacts application, ScoringRunView scoring, PolicyDecision result, OffsetDateTime now) {
        if (result.recommendation() == Recommendation.MANUAL_REVIEW) {
            return null;
        }
        boolean approved = result.recommendation() == Recommendation.AUTO_APPROVE;
        return decisions.save(new CreditDecision(
                null,
                application.id(),
                approved ? DecisionType.APPROVED : DecisionType.REJECTED,
                result.reason(),
                approved ? application.amount() : null,
                approved ? application.termMonths() : null,
                approved ? scoring.interestRate() : null,
                DecisionMode.AUTO,
                null,
                now));
    }

    private static AutomaticDecision toApplicationDecision(Recommendation recommendation) {
        return switch (recommendation) {
            case AUTO_APPROVE -> AutomaticDecision.APPROVE;
            case AUTO_REJECT -> AutomaticDecision.REJECT;
            case MANUAL_REVIEW -> AutomaticDecision.REFER;
        };
    }

    private static Map<String, Object> details(
            PolicyDecision result,
            ScoringRunView scoring,
            boolean knownClient,
            boolean documentsCurrent,
            CreditDecision decision) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("actor", "система");
        details.put("mode", DecisionMode.AUTO.name());
        details.put("recommendation", result.recommendation().name());
        details.put("reason", result.reason());
        details.put("score", scoring.score());
        details.put("pdn", scoring.pdn());
        details.put("knownClient", knownClient);
        details.put("documentsCurrent", documentsCurrent);
        if (decision != null && decision.id() != null) {
            details.put("decisionId", decision.id());
            details.put("decision", decision.decision().name());
        }
        return details;
    }
}
