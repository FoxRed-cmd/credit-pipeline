package ru.vivt.creditpipeline.accounts.usecase.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Формат нового адреса: пустой, длинный и без домена отклоняются с русским текстом. */
class EmailAddressValidatorTest {

    private final EmailAddressValidator validator = new EmailAddressValidator();

    @Test
    void acceptsOrdinaryAddress() {
        assertThat(validator.validate(" client-new@example.com ")).isEmpty();
    }

    @Test
    void blankAddressAsksForEmail() {
        assertThat(validator.validate("  ")).containsEntry("newEmail", "Укажите почту");
        assertThat(validator.validate(null)).containsEntry("newEmail", "Укажите почту");
    }

    @Test
    void addressWithoutDomainOrWithSpacesIsRejected() {
        assertThat(validator.validate("client.example.com"))
                .containsEntry("newEmail", "Почта в формате name@example.com");
        assertThat(validator.validate("client @example.com"))
                .containsEntry("newEmail", "Почта в формате name@example.com");
        assertThat(validator.validate("client@example")).containsEntry("newEmail", "Почта в формате name@example.com");
    }

    @Test
    void tooLongAddressIsRejected() {
        String longAddress = "a".repeat(250) + "@example.com";

        assertThat(validator.validate(longAddress)).containsEntry("newEmail", "Не длиннее 255 символов");
    }

    @Test
    void normalizesCaseAndSpaces() {
        assertThat(EmailAddressValidator.normalize("  Client.New@Example.COM ")).isEqualTo("client.new@example.com");
    }
}
