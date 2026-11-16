package ru.vivt.creditpipeline.decision.domain.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import ru.vivt.creditpipeline.decision.domain.model.DecisionInput;
import ru.vivt.creditpipeline.decision.domain.model.PolicyDecision;
import ru.vivt.creditpipeline.decision.domain.model.Recommendation;

/**
 * Кредитная политика (спека 01 §3.2): сначала жёсткие автоотказы, затем автоодобрение
 * только для известного клиента с актуальными документами, иначе — очередь исключений.
 */
public class AutoDecisionPolicy {

    public static final int MIN_SCORE = 350;
    public static final int AUTO_APPROVE_MIN_SCORE = 600;
    public static final BigDecimal MAX_PDN_FOR_APPROVAL = BigDecimal.valueOf(40);
    public static final BigDecimal MAX_PDN = BigDecimal.valueOf(65);
    public static final BigDecimal MAX_AUTO_APPROVE_AMOUNT = BigDecimal.valueOf(1_000_000);
    public static final int MAX_TERM_MONTHS = 60;
    public static final int MIN_AGE_AT_MATURITY = 21;
    public static final int MAX_AGE_AT_MATURITY = 65;

    public PolicyDecision decide(DecisionInput input) {
        PolicyDecision hardReject = hardReject(input);
        if (hardReject != null) {
            return hardReject;
        }
        List<String> manualReasons = manualReasons(input);
        if (manualReasons.isEmpty()) {
            return new PolicyDecision(
                    Recommendation.AUTO_APPROVE,
                    "Известный клиент, документы актуальны, балл %d и ПДН %s %% в пределах лимитов"
                            .formatted(input.score(), input.pdn().toPlainString()));
        }
        return new PolicyDecision(Recommendation.MANUAL_REVIEW, String.join("; ", manualReasons));
    }

    private static PolicyDecision hardReject(DecisionInput input) {
        if (input.score() < MIN_SCORE) {
            return reject("Недостаточная кредитоспособность: балл %d ниже %d".formatted(input.score(), MIN_SCORE));
        }
        if (input.pdn().compareTo(MAX_PDN) > 0) {
            return reject("Недопустимая долговая нагрузка: ПДН %s %% выше %s %%"
                    .formatted(input.pdn().toPlainString(), MAX_PDN.toPlainString()));
        }
        if (input.currentDelinquency()) {
            return reject("Действующая просрочка по данным БКИ");
        }
        if (input.ageAtMaturity() < MIN_AGE_AT_MATURITY || input.ageAtMaturity() > MAX_AGE_AT_MATURITY) {
            return reject("Возраст на дату погашения %d лет вне кредитной политики %d–%d"
                    .formatted(input.ageAtMaturity(), MIN_AGE_AT_MATURITY, MAX_AGE_AT_MATURITY));
        }
        return null;
    }

    private static List<String> manualReasons(DecisionInput input) {
        List<String> reasons = new ArrayList<>();
        if (!input.knownClient()) {
            reasons.add("новый клиент: нет выданных или одобренных заявок за 12 месяцев");
        }
        if (!input.documentsCurrent()) {
            reasons.add("документы не проверены сотрудником за последние 12 месяцев");
        }
        if (input.score() < AUTO_APPROVE_MIN_SCORE) {
            reasons.add("балл %d ниже %d".formatted(input.score(), AUTO_APPROVE_MIN_SCORE));
        }
        if (input.pdn().compareTo(MAX_PDN_FOR_APPROVAL) > 0) {
            reasons.add("ПДН %s %% выше %s %%"
                    .formatted(input.pdn().toPlainString(), MAX_PDN_FOR_APPROVAL.toPlainString()));
        }
        if (input.amount().compareTo(MAX_AUTO_APPROVE_AMOUNT) > 0) {
            reasons.add("сумма %s ₽ выше лимита %s ₽"
                    .formatted(input.amount().toPlainString(), MAX_AUTO_APPROVE_AMOUNT.toPlainString()));
        }
        if (input.termMonths() > MAX_TERM_MONTHS) {
            reasons.add("срок %d мес. больше %d мес.".formatted(input.termMonths(), MAX_TERM_MONTHS));
        }
        return reasons;
    }

    private static PolicyDecision reject(String reason) {
        return new PolicyDecision(Recommendation.AUTO_REJECT, reason);
    }
}
