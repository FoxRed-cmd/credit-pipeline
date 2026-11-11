package ru.vivt.creditpipeline.applications.domain.model;

import java.time.OffsetDateTime;

/**
 * Один переход статуса; создание заявки — строка с {@code from == null}. Автор перехода
 * хранится снимком (id и email), без связи с модулем учётных записей.
 */
public record StatusHistory(
        Long id,
        Long applicationId,
        ApplicationStatus from,
        ApplicationStatus to,
        String event,
        String comment,
        Long changedByUserId,
        String changedByEmail,
        OffsetDateTime changedAt) {}
