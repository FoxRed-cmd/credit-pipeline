package ru.vivt.creditpipeline.accounts.usecase.port.in;

import java.util.Optional;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;

/** Чтение ожидающего адреса для {@code GET /me}: пока ссылку не открыли, действует прежний. */
public interface PendingEmailChangeQuery {

    Optional<PendingEmailChangeView> findPendingFor(long userId);
}
