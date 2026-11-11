package ru.vivt.creditpipeline.core.domain.model;

import java.time.OffsetDateTime;

/** Один переход статуса; создание заявки — строка с {@code from == null}. */
public record StatusHistory(
        Long id,
        Long applicationId,
        ApplicationStatus from,
        ApplicationStatus to,
        String event,
        String comment,
        String changedByEmail,
        OffsetDateTime changedAt) {}
