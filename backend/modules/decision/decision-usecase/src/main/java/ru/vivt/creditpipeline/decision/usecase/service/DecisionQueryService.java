package ru.vivt.creditpipeline.decision.usecase.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.decision.api.port.DecisionQuery;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;

/** Последнее решение заявки для карточки; автора ручного решения показывает почтой. */
@Service
@Transactional(readOnly = true)
public class DecisionQueryService implements DecisionQuery {

    private final CreditDecisionRepository decisions;
    private final UserDirectory users;

    public DecisionQueryService(CreditDecisionRepository decisions, UserDirectory users) {
        this.decisions = decisions;
        this.users = users;
    }

    @Override
    public Optional<DecisionSummary> findLatest(long applicationId) {
        return decisions.findLatest(applicationId).map(this::toSummary);
    }

    private DecisionSummary toSummary(CreditDecision decision) {
        String decidedBy = decision.decidedBy() == null
                ? null
                : users.findById(decision.decidedBy()).map(UserSummary::email).orElse(null);
        return DecisionSummaries.from(decision, decidedBy);
    }
}
