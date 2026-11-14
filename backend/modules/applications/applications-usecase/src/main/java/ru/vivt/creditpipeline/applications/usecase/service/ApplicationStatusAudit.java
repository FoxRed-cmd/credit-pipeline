package ru.vivt.creditpipeline.applications.usecase.service;

import java.util.LinkedHashMap;
import java.util.Map;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;

/**
 * Одна точка записи аудита смены статуса. Терминальные события (решение, подпись, отказ,
 * выдача, истечение срока) пишут собственное действие, поэтому сюда не попадают.
 */
final class ApplicationStatusAudit {

    static AuditEntry byUser(
            CurrentUser actor, CreditApplication from, CreditApplication to, ApplicationEvent event, String reason) {
        return byUser(actor, from, to, event, reason, Map.of());
    }

    static AuditEntry byUser(
            CurrentUser actor,
            CreditApplication from,
            CreditApplication to,
            ApplicationEvent event,
            String reason,
            Map<String, Object> extra) {
        Map<String, Object> details = details(from.status(), to.status(), event, reason);
        details.putAll(extra);
        return new AuditEntry(actor.id(), AuditAction.STATUS_CHANGE, "CreditApplication", to.id(), details);
    }

    static AuditEntry bySystem(CreditApplication from, CreditApplication to, ApplicationEvent event, String reason) {
        Map<String, Object> details = details(from.status(), to.status(), event, reason);
        details.put("actor", "система");
        return new AuditEntry(null, AuditAction.STATUS_CHANGE, "CreditApplication", to.id(), details);
    }

    private static Map<String, Object> details(
            ApplicationStatus from, ApplicationStatus to, ApplicationEvent event, String reason) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", from.name());
        details.put("to", to.name());
        details.put("event", event.code());
        if (reason != null && !reason.isBlank()) {
            details.put("reason", reason);
        }
        return details;
    }

    private ApplicationStatusAudit() {}
}
