package ru.vivt.creditpipeline.applications.domain.service;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

/**
 * Таблица переходов {@code ApplicationStatus × ApplicationEvent} (спека 01 §3.1).
 *
 * <p>Возвращает целевой статус или пустой {@link Optional}: превращать отказ в публичное
 * исключение — задача прикладного слоя, поэтому домен не зависит от ошибок контракта.
 * Роль передаётся строкой ({@code CLIENT}/{@code OFFICER}/{@code ADMIN}): {@code Role}
 * живёт в {@code accounts-api}, а домен заявок не зависит от чужих контрактов.
 */
public final class ApplicationTransitions {

    private static final List<Transition> TRANSITIONS = List.of(
            new Transition(
                    ApplicationStatus.DRAFT, ApplicationEvent.SUBMIT, ApplicationStatus.SUBMITTED, Initiator.CLIENT),
            new Transition(
                    ApplicationStatus.SUBMITTED,
                    ApplicationEvent.AUTO_CHECK,
                    ApplicationStatus.DOCUMENT_CHECK,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.DOCUMENT_CHECK,
                    ApplicationEvent.REQUEST_DOCUMENTS,
                    ApplicationStatus.NEEDS_DOCUMENTS,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.UNDER_REVIEW,
                    ApplicationEvent.REQUEST_DOCUMENTS,
                    ApplicationStatus.NEEDS_DOCUMENTS,
                    Initiator.OFFICER),
            new Transition(
                    ApplicationStatus.NEEDS_DOCUMENTS,
                    ApplicationEvent.RESUBMIT,
                    ApplicationStatus.SUBMITTED,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.DOCUMENT_CHECK,
                    ApplicationEvent.START_SCORING,
                    ApplicationStatus.SCORING,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.SCORING,
                    ApplicationEvent.APPROVE_AUTOMATICALLY,
                    ApplicationStatus.APPROVED,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.SCORING,
                    ApplicationEvent.REJECT_AUTOMATICALLY,
                    ApplicationStatus.REJECTED,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.SCORING,
                    ApplicationEvent.REFER_TO_OFFICER,
                    ApplicationStatus.UNDER_REVIEW,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.DOCUMENT_CHECK,
                    ApplicationEvent.ESCALATE,
                    ApplicationStatus.UNDER_REVIEW,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.SCORING,
                    ApplicationEvent.ESCALATE,
                    ApplicationStatus.UNDER_REVIEW,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.UNDER_REVIEW,
                    ApplicationEvent.RERUN_SCORING,
                    ApplicationStatus.SCORING,
                    Initiator.OFFICER),
            new Transition(
                    ApplicationStatus.UNDER_REVIEW,
                    ApplicationEvent.APPROVE,
                    ApplicationStatus.APPROVED,
                    Initiator.OFFICER),
            new Transition(
                    ApplicationStatus.UNDER_REVIEW,
                    ApplicationEvent.REJECT,
                    ApplicationStatus.REJECTED,
                    Initiator.OFFICER),
            new Transition(
                    ApplicationStatus.APPROVED,
                    ApplicationEvent.SIGN,
                    ApplicationStatus.CONTRACT_SIGNED,
                    Initiator.CLIENT),
            new Transition(
                    ApplicationStatus.APPROVED,
                    ApplicationEvent.DECLINE,
                    ApplicationStatus.CANCELLED,
                    Initiator.CLIENT),
            new Transition(
                    ApplicationStatus.APPROVED,
                    ApplicationEvent.EXPIRE_OFFER,
                    ApplicationStatus.EXPIRED,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.CONTRACT_SIGNED,
                    ApplicationEvent.ISSUE,
                    ApplicationStatus.ISSUED,
                    Initiator.SYSTEM),
            new Transition(
                    ApplicationStatus.CONTRACT_SIGNED,
                    ApplicationEvent.ISSUE_MANUALLY,
                    ApplicationStatus.ISSUED,
                    Initiator.OFFICER),
            new Transition(
                    ApplicationStatus.CONTRACT_SIGNED,
                    ApplicationEvent.ISSUE_MANUALLY,
                    ApplicationStatus.ISSUED,
                    Initiator.ADMIN));

    public static Optional<ApplicationStatus> byUser(ApplicationStatus from, ApplicationEvent event, String roleName) {
        return find(from, event, transition -> transition.initiator().allows(roleName))
                .map(Transition::to);
    }

    public static Optional<ApplicationStatus> bySystem(ApplicationStatus from, ApplicationEvent event) {
        return find(from, event, transition -> transition.initiator() == Initiator.SYSTEM)
                .map(Transition::to);
    }

    private static Optional<Transition> find(
            ApplicationStatus from, ApplicationEvent event, Predicate<Transition> filter) {
        return TRANSITIONS.stream()
                .filter(transition -> transition.from() == from && transition.event() == event)
                .filter(filter)
                .findFirst();
    }

    private record Transition(
            ApplicationStatus from, ApplicationEvent event, ApplicationStatus to, Initiator initiator) {}

    private enum Initiator {
        SYSTEM,
        CLIENT,
        OFFICER,
        ADMIN;

        boolean allows(String roleName) {
            return switch (this) {
                case SYSTEM -> false;
                case CLIENT -> "CLIENT".equals(roleName);
                case OFFICER -> "OFFICER".equals(roleName);
                case ADMIN -> "ADMIN".equals(roleName);
            };
        }
    }

    private ApplicationTransitions() {}
}
