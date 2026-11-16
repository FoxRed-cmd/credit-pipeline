package ru.vivt.creditpipeline.accounts.adapter.web.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;
import ru.vivt.creditpipeline.api.model.PendingEmailDto;

/**
 * Ожидающая смена почты в контракте {@code /me}: адрес, когда запросили и до какого момента
 * действует ссылка из письма. Имена полей совпадают, поэтому маппинг описания не требует
 * (ADR 0008).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PendingEmailWebMapper {

    PendingEmailDto toDto(PendingEmailChangeView pending);
}
