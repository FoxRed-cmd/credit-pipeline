package ru.vivt.creditpipeline.identity.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IdentityCodeHasherTest {

    private final IdentityCodeHasher hasher = new IdentityCodeHasher("server-secret");

    @Test
    void hashUsesSaltAndServerSecret() {
        String hash = hasher.hash("123456", "00112233445566778899aabbccddeeff");

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(hasher.hash("123456", "ffeeddccbbaa99887766554433221100")).isNotEqualTo(hash);
        assertThat(new IdentityCodeHasher("another-secret").hash("123456", "00112233445566778899aabbccddeeff"))
                .isNotEqualTo(hash);
    }

    @Test
    void matchesOnlyTheSameCodeAndSalt() {
        String salt = "00112233445566778899aabbccddeeff";
        String hash = hasher.hash("123456", salt);

        assertThat(hasher.matches("123456", salt, hash)).isTrue();
        assertThat(hasher.matches("654321", salt, hash)).isFalse();
        assertThat(hasher.matches("123456", "ffeeddccbbaa99887766554433221100", hash))
                .isFalse();
        assertThat(hasher.matches("123456", salt, null)).isFalse();
    }
}
