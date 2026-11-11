package ru.vivt.creditpipeline.clients.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PassportMaskerTest {

    @Test
    void hidesSeriesAndKeepsNumber() {
        assertThat(PassportMasker.mask("123456")).isEqualTo("**** 123456");
    }

    @Test
    void hidesEverythingWhenNumberIsMissing() {
        assertThat(PassportMasker.mask(null)).isEqualTo("****");
    }
}
