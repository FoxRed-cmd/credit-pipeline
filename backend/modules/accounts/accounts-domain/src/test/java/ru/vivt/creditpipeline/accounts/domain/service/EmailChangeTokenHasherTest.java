package ru.vivt.creditpipeline.accounts.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Хеш токена из письма: в базе лежит HMAC-SHA256, а сам токен не восстанавливается. Секрет
 * обязателен, иначе смена почты стартовала бы с пустым ключом.
 */
class EmailChangeTokenHasherTest {

    private static final String TOKEN = "k3Jd9sQ2mXf1c0pL7vT4bN8rW5yH6aZ";

    private final EmailChangeTokenHasher hasher = new EmailChangeTokenHasher("server-secret");

    @Test
    void hashIsDeterministicHexAndDoesNotContainTheToken() {
        String hash = hasher.hash(TOKEN);

        assertThat(hash).isEqualTo(hasher.hash(TOKEN)).matches("[0-9a-f]{64}").doesNotContain(TOKEN);
    }

    @Test
    void differentSecretsProduceDifferentHashes() {
        String other = new EmailChangeTokenHasher("another-secret").hash(TOKEN);

        assertThat(other).isNotEqualTo(hasher.hash(TOKEN));
    }

    @Test
    void matchesAcceptsTheSameTokenOnly() {
        String hash = hasher.hash(TOKEN);

        assertThat(hasher.matches(TOKEN, hash)).isTrue();
        assertThat(hasher.matches(TOKEN + "x", hash)).isFalse();
        assertThat(hasher.matches(TOKEN, null)).isFalse();
    }

    @Test
    void blankSecretIsAConfigurationError() {
        assertThatThrownBy(() -> new EmailChangeTokenHasher(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Секрет");
    }
}
