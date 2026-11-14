package ru.vivt.creditpipeline.applications.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

/**
 * Матрица переходов спеки 01 §3.1: каждая разрешённая пара даёт целевой статус, каждая
 * запрещённая — пустой результат. Роль передаётся строкой: домен не зависит от accounts-api.
 */
class ApplicationTransitionsTest {

    private static final String CLIENT = "CLIENT";
    private static final String OFFICER = "OFFICER";
    private static final String ADMIN = "ADMIN";
    private static final List<String> ROLES = List.of(CLIENT, OFFICER, ADMIN);

    static Stream<Arguments> allowedUserTransitions() {
        return Stream.of(
                Arguments.of(ApplicationStatus.DRAFT, ApplicationEvent.SUBMIT, CLIENT, ApplicationStatus.SUBMITTED),
                Arguments.of(
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationEvent.REQUEST_DOCUMENTS,
                        OFFICER,
                        ApplicationStatus.NEEDS_DOCUMENTS),
                Arguments.of(
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationEvent.RERUN_SCORING,
                        OFFICER,
                        ApplicationStatus.SCORING),
                Arguments.of(
                        ApplicationStatus.UNDER_REVIEW, ApplicationEvent.APPROVE, OFFICER, ApplicationStatus.APPROVED),
                Arguments.of(
                        ApplicationStatus.UNDER_REVIEW, ApplicationEvent.REJECT, OFFICER, ApplicationStatus.REJECTED),
                Arguments.of(
                        ApplicationStatus.APPROVED, ApplicationEvent.SIGN, CLIENT, ApplicationStatus.CONTRACT_SIGNED),
                Arguments.of(ApplicationStatus.APPROVED, ApplicationEvent.DECLINE, CLIENT, ApplicationStatus.CANCELLED),
                Arguments.of(
                        ApplicationStatus.CONTRACT_SIGNED,
                        ApplicationEvent.ISSUE_MANUALLY,
                        OFFICER,
                        ApplicationStatus.ISSUED),
                Arguments.of(
                        ApplicationStatus.CONTRACT_SIGNED,
                        ApplicationEvent.ISSUE_MANUALLY,
                        ADMIN,
                        ApplicationStatus.ISSUED));
    }

    static Stream<Arguments> allowedSystemTransitions() {
        return Stream.of(
                Arguments.of(
                        ApplicationStatus.SUBMITTED, ApplicationEvent.AUTO_CHECK, ApplicationStatus.DOCUMENT_CHECK),
                Arguments.of(
                        ApplicationStatus.DOCUMENT_CHECK,
                        ApplicationEvent.REQUEST_DOCUMENTS,
                        ApplicationStatus.NEEDS_DOCUMENTS),
                Arguments.of(ApplicationStatus.NEEDS_DOCUMENTS, ApplicationEvent.RESUBMIT, ApplicationStatus.SUBMITTED),
                Arguments.of(
                        ApplicationStatus.DOCUMENT_CHECK, ApplicationEvent.START_SCORING, ApplicationStatus.SCORING),
                Arguments.of(
                        ApplicationStatus.SCORING, ApplicationEvent.APPROVE_AUTOMATICALLY, ApplicationStatus.APPROVED),
                Arguments.of(
                        ApplicationStatus.SCORING, ApplicationEvent.REJECT_AUTOMATICALLY, ApplicationStatus.REJECTED),
                Arguments.of(
                        ApplicationStatus.SCORING, ApplicationEvent.REFER_TO_OFFICER, ApplicationStatus.UNDER_REVIEW),
                Arguments.of(
                        ApplicationStatus.DOCUMENT_CHECK, ApplicationEvent.ESCALATE, ApplicationStatus.UNDER_REVIEW),
                Arguments.of(ApplicationStatus.SCORING, ApplicationEvent.ESCALATE, ApplicationStatus.UNDER_REVIEW),
                Arguments.of(ApplicationStatus.APPROVED, ApplicationEvent.EXPIRE_OFFER, ApplicationStatus.EXPIRED),
                Arguments.of(ApplicationStatus.CONTRACT_SIGNED, ApplicationEvent.ISSUE, ApplicationStatus.ISSUED));
    }

    @ParameterizedTest
    @MethodSource("allowedUserTransitions")
    void allowedUserTransitionMovesToTarget(
            ApplicationStatus from, ApplicationEvent event, String roleName, ApplicationStatus target) {
        assertThat(ApplicationTransitions.byUser(from, event, roleName)).contains(target);
    }

    @ParameterizedTest
    @MethodSource("allowedSystemTransitions")
    void allowedSystemTransitionMovesToTarget(
            ApplicationStatus from, ApplicationEvent event, ApplicationStatus target) {
        assertThat(ApplicationTransitions.bySystem(from, event)).contains(target);
    }

    @Test
    void everyPairOutsideTheMatrixIsRejected() {
        for (ApplicationStatus from : ApplicationStatus.values()) {
            for (ApplicationEvent event : ApplicationEvent.values()) {
                for (String roleName : ROLES) {
                    if (allowedFor(from, event, roleName)) {
                        continue;
                    }
                    assertThat(ApplicationTransitions.byUser(from, event, roleName))
                            .as("%s + %s (%s)", from, event, roleName)
                            .isEmpty();
                }
                assertThat(ApplicationTransitions.byUser(from, event, "UNKNOWN"))
                        .as("%s + %s (неизвестная роль)", from, event)
                        .isEmpty();
                if (allowedBySystem(from, event)) {
                    continue;
                }
                assertThat(ApplicationTransitions.bySystem(from, event))
                        .as("%s + %s (система)", from, event)
                        .isEmpty();
            }
        }
    }

    @Test
    void systemEventIsNotAvailableToAHumanRole() {
        assertThat(ApplicationTransitions.byUser(
                        ApplicationStatus.SCORING, ApplicationEvent.APPROVE_AUTOMATICALLY, OFFICER))
                .isEmpty();
    }

    @Test
    void systemCannotPerformClientTransition() {
        assertThat(ApplicationTransitions.bySystem(ApplicationStatus.DRAFT, ApplicationEvent.SUBMIT))
                .isEmpty();
    }

    @Test
    void eventCodesMatchSpecNames() {
        assertThat(ApplicationEvent.SUBMIT.code()).isEqualTo("submit");
        assertThat(ApplicationEvent.AUTO_CHECK.code()).isEqualTo("autoCheck");
        assertThat(ApplicationEvent.REQUEST_DOCUMENTS.code()).isEqualTo("requestDocuments");
        assertThat(ApplicationEvent.RESUBMIT.code()).isEqualTo("resubmit");
        assertThat(ApplicationEvent.START_SCORING.code()).isEqualTo("startScoring");
        assertThat(ApplicationEvent.APPROVE_AUTOMATICALLY.code()).isEqualTo("approveAutomatically");
        assertThat(ApplicationEvent.REJECT_AUTOMATICALLY.code()).isEqualTo("rejectAutomatically");
        assertThat(ApplicationEvent.REFER_TO_OFFICER.code()).isEqualTo("referToOfficer");
        assertThat(ApplicationEvent.ESCALATE.code()).isEqualTo("escalate");
        assertThat(ApplicationEvent.RERUN_SCORING.code()).isEqualTo("rerunScoring");
        assertThat(ApplicationEvent.APPROVE.code()).isEqualTo("approve");
        assertThat(ApplicationEvent.REJECT.code()).isEqualTo("reject");
        assertThat(ApplicationEvent.SIGN.code()).isEqualTo("sign");
        assertThat(ApplicationEvent.DECLINE.code()).isEqualTo("decline");
        assertThat(ApplicationEvent.EXPIRE_OFFER.code()).isEqualTo("expireOffer");
        assertThat(ApplicationEvent.ISSUE.code()).isEqualTo("issue");
        assertThat(ApplicationEvent.ISSUE_MANUALLY.code()).isEqualTo("issueManually");
    }

    private static boolean allowedFor(ApplicationStatus from, ApplicationEvent event, String roleName) {
        return switch (roleName) {
            case CLIENT ->
                (from == ApplicationStatus.DRAFT && event == ApplicationEvent.SUBMIT)
                        || (from == ApplicationStatus.APPROVED
                                && (event == ApplicationEvent.SIGN || event == ApplicationEvent.DECLINE));
            case OFFICER ->
                (from == ApplicationStatus.UNDER_REVIEW
                                && (event == ApplicationEvent.REQUEST_DOCUMENTS
                                        || event == ApplicationEvent.RERUN_SCORING
                                        || event == ApplicationEvent.APPROVE
                                        || event == ApplicationEvent.REJECT))
                        || (from == ApplicationStatus.CONTRACT_SIGNED && event == ApplicationEvent.ISSUE_MANUALLY);
            case ADMIN -> from == ApplicationStatus.CONTRACT_SIGNED && event == ApplicationEvent.ISSUE_MANUALLY;
            default -> false;
        };
    }

    private static boolean allowedBySystem(ApplicationStatus from, ApplicationEvent event) {
        return switch (from) {
            case SUBMITTED -> event == ApplicationEvent.AUTO_CHECK;
            case DOCUMENT_CHECK ->
                event == ApplicationEvent.REQUEST_DOCUMENTS
                        || event == ApplicationEvent.START_SCORING
                        || event == ApplicationEvent.ESCALATE;
            case NEEDS_DOCUMENTS -> event == ApplicationEvent.RESUBMIT;
            case SCORING ->
                event == ApplicationEvent.APPROVE_AUTOMATICALLY
                        || event == ApplicationEvent.REJECT_AUTOMATICALLY
                        || event == ApplicationEvent.REFER_TO_OFFICER
                        || event == ApplicationEvent.ESCALATE;
            case APPROVED -> event == ApplicationEvent.EXPIRE_OFFER;
            case CONTRACT_SIGNED -> event == ApplicationEvent.ISSUE;
            default -> false;
        };
    }
}
