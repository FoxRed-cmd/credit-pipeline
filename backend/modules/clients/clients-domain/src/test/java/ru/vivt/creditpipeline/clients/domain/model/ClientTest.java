package ru.vivt.creditpipeline.clients.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Замок профиля: явная отметка или первая проверка документов у строк до V2001 (ADR 0022). */
class ClientTest {

    private static final OffsetDateTime VERIFIED_AT = OffsetDateTime.parse("2026-11-10T10:00:00Z");
    private static final OffsetDateTime LOCKED_AT = OffsetDateTime.parse("2026-11-12T10:00:00Z");

    @Test
    void profileWithoutVerificationIsNotLocked() {
        Client client = client(null, null);

        assertThat(client.profileLocked()).isFalse();
        assertThat(client.profileLockedSince()).isNull();
    }

    @Test
    void verifiedDocumentsLockProfileEvenWithoutExplicitMark() {
        Client client = client(VERIFIED_AT, null);

        assertThat(client.profileLocked()).isTrue();
        assertThat(client.profileLockedSince()).isEqualTo(VERIFIED_AT);
    }

    @Test
    void explicitLockMomentWinsOverVerification() {
        Client client = client(VERIFIED_AT, LOCKED_AT);

        assertThat(client.profileLockedSince()).isEqualTo(LOCKED_AT);
    }

    private static Client client(OffsetDateTime verifiedAt, OffsetDateTime lockedAt) {
        return new Client(
                42L,
                7L,
                "Блинов",
                "Кирилл",
                "Дмитриевич",
                LocalDate.of(1998, 4, 12),
                "+79001234567",
                "1234",
                "123456",
                verifiedAt,
                null,
                lockedAt);
    }
}
