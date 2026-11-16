package ru.vivt.creditpipeline.accounts.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;
import ru.vivt.creditpipeline.api.model.PendingEmailDto;

/**
 * Ожидающая смена почты в контракте {@code /me}: адрес, когда запросили и до какого момента
 * действует ссылка из письма.
 */
@Component
public class PendingEmailWebMapper {

    public PendingEmailDto toDto(PendingEmailChangeView pending) {
        return new PendingEmailDto(pending.newEmail(), pending.requestedAt(), pending.expiresAt());
    }
}
