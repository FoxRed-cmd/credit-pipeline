package ru.vivt.creditpipeline.identity.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PhoneMaskerTest {

    @Test
    void masksRussianNumberKeepingOnlyLastFourDigits() {
        assertThat(PhoneMasker.mask("+79001234567")).isEqualTo("+7 *** 45-67");
        assertThat(PhoneMasker.mask("79001234567")).isEqualTo("+7 *** 45-67");
        assertThat(PhoneMasker.mask("+7 (900) 123-45-67")).isEqualTo("+7 *** 45-67");
    }

    @Test
    void shortOrMissingPhoneStaysOpaque() {
        assertThat(PhoneMasker.mask(null)).isEqualTo("***");
        assertThat(PhoneMasker.mask(" ")).isEqualTo("***");
        assertThat(PhoneMasker.mask("123")).isEqualTo("***");
    }
}
