package ru.vivt.creditpipeline.decision.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.decision.domain.model.DecisionInput;
import ru.vivt.creditpipeline.decision.domain.model.PolicyDecision;
import ru.vivt.creditpipeline.decision.domain.model.Recommendation;

/** Границы кредитной политики (спека 01 §3.2, тикет 06). */
class AutoDecisionPolicyTest {

    private final AutoDecisionPolicy policy = new AutoDecisionPolicy();

    @Test
    void scoreBelowThreeHundredFiftyIsAutoRejected() {
        assertThat(policy.decide(input(349, "30", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.AUTO_REJECT);
    }

    @Test
    void scoreThreeHundredFiftyIsNotHardRejected() {
        PolicyDecision decision = policy.decide(input(350, "30", "450000", 36));

        assertThat(decision.recommendation()).isEqualTo(Recommendation.MANUAL_REVIEW);
        assertThat(decision.reason()).contains("балл 350 ниже 600");
    }

    @Test
    void scoreFiveHundredNinetyNineIsManualAndSixHundredIsApproved() {
        assertThat(policy.decide(input(599, "30", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.MANUAL_REVIEW);
        assertThat(policy.decide(input(600, "30", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.AUTO_APPROVE);
    }

    @Test
    void pdnFortyIsApprovedAndFortyOneIsManual() {
        assertThat(policy.decide(input(700, "40", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.AUTO_APPROVE);
        assertThat(policy.decide(input(700, "41", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.MANUAL_REVIEW);
    }

    @Test
    void pdnSixtyFiveIsManualAndSixtySixIsRejected() {
        assertThat(policy.decide(input(700, "65", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.MANUAL_REVIEW);
        assertThat(policy.decide(input(700, "66", "450000", 36)).recommendation())
                .isEqualTo(Recommendation.AUTO_REJECT);
    }

    @Test
    void amountFiveHundredThousandIsApprovedAndAboveIsManual() {
        assertThat(policy.decide(input(700, "30", "500000", 36)).recommendation())
                .isEqualTo(Recommendation.AUTO_APPROVE);
        assertThat(policy.decide(input(700, "30", "500001", 36)).recommendation())
                .isEqualTo(Recommendation.MANUAL_REVIEW);
    }

    @Test
    void termSixtyMonthsIsApprovedAndSixtyOneIsManual() {
        assertThat(policy.decide(input(700, "30", "450000", 60)).recommendation())
                .isEqualTo(Recommendation.AUTO_APPROVE);
        assertThat(policy.decide(input(700, "30", "450000", 61)).recommendation())
                .isEqualTo(Recommendation.MANUAL_REVIEW);
    }

    @Test
    void newClientIsAlwaysReferredToOfficer() {
        PolicyDecision decision = policy.decide(
                new DecisionInput(900, new BigDecimal("10"), false, 35, false, true, new BigDecimal("300000"), 24));

        assertThat(decision.recommendation()).isEqualTo(Recommendation.MANUAL_REVIEW);
        assertThat(decision.reason()).contains("новый клиент");
    }

    @Test
    void staleDocumentsAreReferredToOfficer() {
        PolicyDecision decision = policy.decide(
                new DecisionInput(900, new BigDecimal("10"), false, 35, true, false, new BigDecimal("300000"), 24));

        assertThat(decision.recommendation()).isEqualTo(Recommendation.MANUAL_REVIEW);
        assertThat(decision.reason()).contains("документы");
    }

    @Test
    void currentDelinquencyIsAutoRejected() {
        PolicyDecision decision = policy.decide(
                new DecisionInput(900, new BigDecimal("10"), true, 35, true, true, new BigDecimal("300000"), 24));

        assertThat(decision.recommendation()).isEqualTo(Recommendation.AUTO_REJECT);
        assertThat(decision.reason()).contains("просрочка");
    }

    @Test
    void ageOnMaturityOutsideTwentyOneToSixtyFiveIsAutoRejected() {
        assertThat(policy.decide(input(700, "30", "450000", 36, 20)).recommendation())
                .isEqualTo(Recommendation.AUTO_REJECT);
        assertThat(policy.decide(input(700, "30", "450000", 36, 66)).recommendation())
                .isEqualTo(Recommendation.AUTO_REJECT);
        assertThat(policy.decide(input(700, "30", "450000", 36, 21)).recommendation())
                .isEqualTo(Recommendation.AUTO_APPROVE);
        assertThat(policy.decide(input(700, "30", "450000", 36, 65)).recommendation())
                .isEqualTo(Recommendation.AUTO_APPROVE);
    }

    private static DecisionInput input(int score, String pdn, String amount, int termMonths) {
        return input(score, pdn, amount, termMonths, 35);
    }

    private static DecisionInput input(int score, String pdn, String amount, int termMonths, int ageAtMaturity) {
        return new DecisionInput(
                score, new BigDecimal(pdn), false, ageAtMaturity, true, true, new BigDecimal(amount), termMonths);
    }
}
