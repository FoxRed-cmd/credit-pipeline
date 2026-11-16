package ru.vivt.creditpipeline.accounts.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Ожидание смены почты живёт сутки, одноразово, и до подтверждения новый адрес не действует.
 */
class PendingEmailChangeTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 16, 9, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void pendingChangeExpiresInTwentyFourHours() {
        PendingEmailChange change = PendingEmailChange.pending(7L, "new@example.com", "hash", NOW);

        assertThat(change.id()).isNull();
        assertThat(change.userId()).isEqualTo(7L);
        assertThat(change.newEmail()).isEqualTo("new@example.com");
        assertThat(change.expiresAt()).isEqualTo(NOW.plusHours(24));
        assertThat(change.createdAt()).isEqualTo(NOW);
        assertThat(change.isUsed()).isFalse();
        assertThat(change.isExpired(NOW.plusHours(23))).isFalse();
        assertThat(change.isExpired(NOW.plusHours(24))).isTrue();
    }

    @Test
    void usedChangeKeepsTheMomentAndIgnoresTheSecondUse() {
        PendingEmailChange change = PendingEmailChange.pending(7L, "new@example.com", "hash", NOW);

        PendingEmailChange used = change.markUsed(NOW.plusMinutes(5));
        PendingEmailChange again = used.markUsed(NOW.plusHours(1));

        assertThat(used.isUsed()).isTrue();
        assertThat(used.usedAt()).isEqualTo(NOW.plusMinutes(5));
        assertThat(again.usedAt()).isEqualTo(NOW.plusMinutes(5));
    }
}
