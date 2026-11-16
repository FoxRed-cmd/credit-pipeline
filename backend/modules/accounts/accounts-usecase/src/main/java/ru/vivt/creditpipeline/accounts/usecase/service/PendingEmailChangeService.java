package ru.vivt.creditpipeline.accounts.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.usecase.port.in.PendingEmailChangeQuery;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;

/**
 * Ожидающий адрес для {@code GET /me}. Истёкшее ожидание не показывается: ссылка уже не
 * работает, и пользователю нужно запросить смену заново, а не ждать письмо, которого нет.
 */
@Service
@Transactional(readOnly = true)
public class PendingEmailChangeService implements PendingEmailChangeQuery {

    private final PendingEmailChangeRepository pendingChanges;
    private final Clock clock;

    public PendingEmailChangeService(PendingEmailChangeRepository pendingChanges, Clock clock) {
        this.pendingChanges = pendingChanges;
        this.clock = clock;
    }

    @Override
    public Optional<PendingEmailChangeView> findPendingFor(long userId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return pendingChanges
                .findActiveByUserId(userId)
                .filter(change -> !change.isExpired(now))
                .map(PendingEmailChangeView::of);
    }
}
