package ru.vivt.creditpipeline.applications.domain.model;

/** Событие статусной модели заявки (спека 01 §3.1). */
public enum ApplicationEvent {
    SUBMIT("submit"),
    AUTO_CHECK("autoCheck"),
    REQUEST_DOCUMENTS("requestDocuments"),
    RESUBMIT("resubmit"),
    START_SCORING("startScoring"),
    APPROVE_AUTOMATICALLY("approveAutomatically"),
    REJECT_AUTOMATICALLY("rejectAutomatically"),
    REFER_TO_OFFICER("referToOfficer"),
    ESCALATE("escalate"),
    RERUN_SCORING("rerunScoring"),
    APPROVE("approve"),
    REJECT("reject"),
    SIGN("sign"),
    DECLINE("decline"),
    EXPIRE_OFFER("expireOffer"),
    ISSUE("issue"),
    ISSUE_MANUALLY("issueManually");

    private final String code;

    ApplicationEvent(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
