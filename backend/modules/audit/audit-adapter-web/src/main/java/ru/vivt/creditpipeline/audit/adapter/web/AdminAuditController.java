package ru.vivt.creditpipeline.audit.adapter.web;

import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.AdminAuditApi;
import ru.vivt.creditpipeline.api.model.AdminAuditListAudit200Response;
import ru.vivt.creditpipeline.audit.adapter.web.mapper.AuditEntryWebMapper;
import ru.vivt.creditpipeline.audit.usecase.port.in.ListAudit;
import ru.vivt.creditpipeline.audit.usecase.query.AuditLogQuery;
import ru.vivt.creditpipeline.audit.usecase.result.AuditPage;

/** Журнал действий: только ADMIN, фильтры по дате, пользователю и действию. */
@RestController
public class AdminAuditController implements AdminAuditApi {

    private final ListAudit listAudit;
    private final AuditEntryWebMapper mapper;

    public AdminAuditController(ListAudit listAudit, AuditEntryWebMapper mapper) {
        this.listAudit = listAudit;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminAuditListAudit200Response> adminAuditListAudit(
            Integer page, Integer size, LocalDate createdFrom, LocalDate createdTo, String actorEmail, String action) {
        AuditPage result = listAudit.list(
                new AuditLogQuery(createdFrom, createdTo, actorEmail, action),
                page == null ? 0 : page,
                size == null ? 20 : size);
        return ResponseEntity.ok(new AdminAuditListAudit200Response(
                result.content().stream().map(mapper::toDto).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()));
    }
}
