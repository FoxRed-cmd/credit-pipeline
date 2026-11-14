package ru.vivt.creditpipeline.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class IdentityVerificationTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 14, 12, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void confirmationLivesFifteenMinutes() {
        IdentityVerification confirmed = pending().confirm(NOW);

        assertThat(confirmed.status()).isEqualTo(IdentityVerificationStatus.CONFIRMED);
        assertThat(confirmed.confirmedAt()).isEqualTo(NOW);
        assertThat(confirmed.validUntil()).isEqualTo(NOW.plusMinutes(15));
        assertThat(confirmed.isConfirmedAndValid(NOW.plusMinutes(14))).isTrue();
        assertThat(confirmed.isConfirmedAndValid(NOW.plusMinutes(15))).isFalse();
    }

    @Test
    void fifthWrongAttemptFailsTheChallenge() {
        IdentityVerification challenge = pending();
        for (int attempt = 1; attempt <= 4; attempt++) {
            challenge = challenge.recordFailedAttempt();
            assertThat(challenge.status()).isEqualTo(IdentityVerificationStatus.PENDING);
        }

        challenge = challenge.recordFailedAttempt();

        assertThat(challenge.status()).isEqualTo(IdentityVerificationStatus.FAILED);
        assertThat(challenge.attempts()).isEqualTo(5);
        assertThat(challenge.attemptsLeft()).isZero();
    }

    @Test
    void codeExpiresAfterFiveMinutes() {
        IdentityVerification challenge = pending();

        assertThat(challenge.isCodeAlive(NOW.plusMinutes(4))).isTrue();
        assertThat(challenge.isCodeAlive(NOW.plusMinutes(5))).isFalse();
        assertThat(challenge.expire().status()).isEqualTo(IdentityVerificationStatus.EXPIRED);
    }

    private IdentityVerification pending() {
        return IdentityVerification.pending(
                10L, 20L, IdentityChannel.SMS, "hash", "salt", NOW, NOW.plusMinutes(5), "127.0.0.1");
    }
}
