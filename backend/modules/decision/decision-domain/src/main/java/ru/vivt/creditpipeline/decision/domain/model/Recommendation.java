package ru.vivt.creditpipeline.decision.domain.model;

/** Итог применения правил кредитной политики (спека 01 §3.2). */
public enum Recommendation {
    AUTO_APPROVE,
    AUTO_REJECT,
    MANUAL_REVIEW
}
