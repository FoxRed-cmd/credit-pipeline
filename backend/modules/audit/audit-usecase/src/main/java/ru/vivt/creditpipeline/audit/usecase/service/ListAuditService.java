package ru.vivt.creditpipeline.audit.usecase.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.domain.model.AuditLogFilter;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;
import ru.vivt.creditpipeline.audit.usecase.port.in.ListAudit;
import ru.vivt.creditpipeline.audit.usecase.port.out.AuditLogRepository;
import ru.vivt.creditpipeline.audit.usecase.query.AuditLogQuery;
import ru.vivt.creditpipeline.audit.usecase.result.AuditEntryView;
import ru.vivt.creditpipeline.audit.usecase.result.AuditPage;
import ru.vivt.creditpipeline.audit.usecase.result.AuditRecordPage;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/**
 * Журнал для админки. Фильтр по email превращается в {@code actor_id} через справочник
 * учётных записей; если такого пользователя нет, журнал пуст и в схему аудита не идём.
 * Даты трактуются как календарные дни: {@code from} включительно, {@code to} + 1 день
 * исключительно.
 */
@Service
@Transactional(readOnly = true)
public class ListAuditService implements ListAudit {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> KNOWN_ACTIONS =
            Arrays.stream(AuditAction.values()).map(Enum::name).collect(Collectors.toUnmodifiableSet());

    private final AuditLogRepository auditLog;
    private final UserDirectory users;

    public ListAuditService(AuditLogRepository auditLog, UserDirectory users) {
        this.auditLog = auditLog;
        this.users = users;
    }

    @Override
    public AuditPage list(AuditLogQuery query, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        validate(query);

        String action = normalizeAction(query.action());
        Long actorId = resolveActor(query.actorEmail());
        if (actorId == null && query.actorEmail() != null && !query.actorEmail().isBlank()) {
            return new AuditPage(List.of(), safePage, safeSize, 0, 0);
        }

        AuditRecordPage stored = auditLog.findPage(
                new AuditLogFilter(startOf(query.from()), startOfNextDay(query.to()), actorId, action),
                safePage,
                safeSize);
        Map<Long, UserSummary> actors = actors(stored.content());
        List<AuditEntryView> content =
                stored.content().stream().map(record -> toView(record, actors)).toList();
        long total = stored.totalElements();
        int totalPages = total == 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);
        return new AuditPage(content, safePage, safeSize, total, totalPages);
    }

    private static void validate(AuditLogQuery query) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (query.from() != null && query.to() != null && query.from().isAfter(query.to())) {
            errors.put("createdTo", "Дата окончания раньше даты начала");
        }
        String action = query.action() == null ? "" : query.action().trim();
        if (!action.isEmpty() && !KNOWN_ACTIONS.contains(action.toUpperCase(Locale.ROOT))) {
            errors.put("action", "Неизвестное действие: " + action);
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
    }

    private static String normalizeAction(String action) {
        return action == null || action.isBlank() ? null : action.trim().toUpperCase(Locale.ROOT);
    }

    private Long resolveActor(String actorEmail) {
        if (actorEmail == null || actorEmail.isBlank()) {
            return null;
        }
        return users.findByEmail(actorEmail.trim()).map(UserSummary::id).orElse(null);
    }

    private Map<Long, UserSummary> actors(List<AuditRecord> records) {
        List<Long> ids = records.stream()
                .map(AuditRecord::actorId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return ids.isEmpty() ? Map.of() : users.findAllByIds(ids);
    }

    private static AuditEntryView toView(AuditRecord record, Map<Long, UserSummary> actors) {
        String email = null;
        if (record.actorId() != null) {
            UserSummary actor = actors.get(record.actorId());
            email = actor == null || actor.email() == null ? "пользователь #" + record.actorId() : actor.email();
        }
        return new AuditEntryView(
                record.id(),
                email,
                record.action(),
                record.entityType(),
                record.entityId(),
                record.details(),
                record.createdAt());
    }

    private static OffsetDateTime startOf(LocalDate date) {
        return date == null ? null : date.atStartOfDay().atOffset(ZoneOffset.UTC);
    }

    private static OffsetDateTime startOfNextDay(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);
    }
}
