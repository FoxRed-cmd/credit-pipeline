package ru.vivt.creditpipeline.core.internal.status;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import ru.vivt.creditpipeline.api.model.ApplicationStatus;
import ru.vivt.creditpipeline.api.model.Role;
import ru.vivt.creditpipeline.core.error.InvalidStatusTransitionException;

/**
 * Единственная таблица переходов {@code ApplicationStatus × ApplicationEvent} (спека 01 §3.1).
 *
 * <p>Сервисный слой не сравнивает статусы руками: он спрашивает таблицу, а роль инициатора
 * проверяется той же строкой. Системные переходы не имеют роли пользователя и вызываются
 * только через {@link #bySystem}.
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

    /** Переход, который пользователь с ролью {@code role} выполняет сейчас. */
    public static ApplicationStatus byUser(ApplicationStatus from, ApplicationEvent event, Role role) {
        return find(from, event, transition -> transition.initiator().allows(role))
                .map(Transition::to)
                .orElseThrow(() -> rejected(from, event, role.name()));
    }

    /** Системный переход конвейера: у него нет пользователя-инициатора. */
    public static ApplicationStatus bySystem(ApplicationStatus from, ApplicationEvent event) {
        return find(from, event, transition -> transition.initiator() == Initiator.SYSTEM)
                .map(Transition::to)
                .orElseThrow(() -> rejected(from, event, "система"));
    }

    private static Optional<Transition> find(
            ApplicationStatus from, ApplicationEvent event, Predicate<Transition> filter) {
        return TRANSITIONS.stream()
                .filter(transition -> transition.from() == from && transition.event() == event)
                .filter(filter)
                .findFirst();
    }

    private static InvalidStatusTransitionException rejected(
            ApplicationStatus from, ApplicationEvent event, String actor) {
        return new InvalidStatusTransitionException(
                "Переход %s из статуса %s недоступен для %s".formatted(event.code(), from, actor));
    }

    private record Transition(
            ApplicationStatus from, ApplicationEvent event, ApplicationStatus to, Initiator initiator) {}

    private enum Initiator {
        SYSTEM,
        CLIENT,
        OFFICER,
        ADMIN;

        boolean allows(Role role) {
            return switch (this) {
                case SYSTEM -> false;
                case CLIENT -> role == Role.CLIENT;
                case OFFICER -> role == Role.OFFICER;
                case ADMIN -> role == Role.ADMIN;
            };
        }
    }

    private ApplicationTransitions() {}
}
