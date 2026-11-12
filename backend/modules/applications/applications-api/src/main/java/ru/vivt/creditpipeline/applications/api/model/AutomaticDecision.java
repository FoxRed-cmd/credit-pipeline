package ru.vivt.creditpipeline.applications.api.model;

/** Исход системного решения по заявке (спека 01 §3.2). */
public enum AutomaticDecision {
    APPROVE,
    REJECT,
    REFER
}
