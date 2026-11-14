package ru.vivt.creditpipeline.decision.usecase.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.model.ManualDecision;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.applications.api.port.OfficerReviewFlow;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.decision.api.event.OfficerDecisionAppliedEvent;
import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.decision.api.model.ManualDecisionRequest;
import ru.vivt.creditpipeline.decision.api.port.InterestRateTable;
import ru.vivt.creditpipeline.decision.api.port.MakeManualDecision;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;
import ru.vivt.creditpipeline.decision.domain.model.DecisionMode;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;
import ru.vivt.creditpipeline.scoring.api.port.ScoringRunsView;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/**
 * Ручное решение специалиста по исключению: сохраняет решение с {@code mode = MANUAL} и
 * автором, переводит заявку из {@code UNDER_REVIEW}, при одобрении помечает документы
 * клиента проверенными и публикует событие для договора и воркфлоу (тикет 10).
 */
@Service
@Transactional
public class ManualDecisionService implements MakeManualDecision {

    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(5_000_000);
    private static final String UNDER_REVIEW = "UNDER_REVIEW";

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationScoringView applications;
    private final ScoringRunsView scoringRuns;
    private final InterestRateTable interestRates;
    private final CreditDecisionRepository decisions;
    private final OfficerReviewFlow officerReview;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public ManualDecisionService(
            CurrentUserQuery currentUserQuery,
            ApplicationScoringView applications,
            ScoringRunsView scoringRuns,
            InterestRateTable interestRates,
            CreditDecisionRepository decisions,
            OfficerReviewFlow officerReview,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.applications = applications;
        this.scoringRuns = scoringRuns;
        this.interestRates = interestRates;
        this.decisions = decisions;
        this.officerReview = officerReview;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public DecisionSummary decide(long applicationId, ManualDecisionRequest request) {
        CurrentUser officer = currentUserQuery.requireCurrentUser();
        if (officer.role() != Role.OFFICER) {
            throw new ForbiddenOperationException("Кредитное решение принимает только кредитный специалист");
        }
        ApplicationFacts application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        if (!UNDER_REVIEW.equals(application.status())) {
            throw new InvalidStatusTransitionException(
                    "Ручное решение доступно только в UNDER_REVIEW, сейчас %s".formatted(application.status()));
        }
        validate(request);
        ScoringRunView scoring = scoringRuns
                .findLatest(applicationId)
                .orElseThrow(
                        () -> new IllegalStateException("У заявки %d нет расчёта скоринга".formatted(applicationId)));

        BigDecimal rate = interestRates.rateFor(scoring.score());
        BigDecimal amount = request.approved() ? request.approvedAmount() : null;
        Integer termMonths = request.approved() ? request.approvedTermMonths() : null;
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditDecision saved = decisions.save(new CreditDecision(
                null,
                applicationId,
                request.approved() ? DecisionType.APPROVED : DecisionType.REJECTED,
                request.reason().trim(),
                amount,
                termMonths,
                request.approved() ? rate : null,
                DecisionMode.MANUAL,
                officer.id(),
                now));

        officerReview.applyManualDecision(
                applicationId,
                new ManualDecision(
                        request.approved(),
                        amount,
                        termMonths,
                        request.reason().trim(),
                        officer.id(),
                        officer.email()));
        events.publishEvent(new OfficerDecisionAppliedEvent(applicationId));
        audit.record(new AuditEntry(
                officer.id(),
                AuditAction.DECISION,
                "CreditApplication",
                applicationId,
                details(saved, scoring, officer)));
        return DecisionSummaries.from(saved, officer.email());
    }

    private static void validate(ManualDecisionRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (request.reason() == null || request.reason().isBlank()) {
            errors.put("reason", "Укажите причину решения");
        }
        if (request.approved()) {
            BigDecimal amount = request.approvedAmount();
            Integer termMonths = request.approvedTermMonths();
            if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0) {
                errors.put("approvedAmount", "Сумма должна быть больше 0 и не больше 5 000 000");
            }
            if (termMonths == null || termMonths < 6 || termMonths > 84) {
                errors.put("approvedTermMonths", "Срок — от 6 до 84 месяцев");
            }
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
    }

    private static Map<String, Object> details(CreditDecision decision, ScoringRunView scoring, CurrentUser officer) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("actor", officer.email());
        details.put("mode", DecisionMode.MANUAL.name());
        details.put("reason", decision.reason());
        details.put("decision", decision.decision().name());
        details.put("score", scoring.score());
        details.put("pdn", scoring.pdn());
        details.put("interestRate", decision.interestRate());
        return details;
    }
}
