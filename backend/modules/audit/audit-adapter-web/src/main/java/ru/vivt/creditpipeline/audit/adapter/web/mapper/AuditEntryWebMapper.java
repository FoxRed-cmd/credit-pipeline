package ru.vivt.creditpipeline.audit.adapter.web.mapper;

import java.util.Map;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.AuditEntryDto;
import ru.vivt.creditpipeline.audit.usecase.result.AuditEntryView;

/** Переводит строку журнала в сгенерированный контракт админки. */
@Component
public class AuditEntryWebMapper {

    public AuditEntryDto toDto(AuditEntryView entry) {
        AuditEntryDto dto = new AuditEntryDto(
                entry.id(),
                entry.action(),
                entry.entityType(),
                entry.details() == null ? Map.of() : entry.details(),
                entry.createdAt());
        dto.setActorEmail(entry.actorEmail());
        dto.setEntityId(entry.entityId());
        return dto;
    }
}
