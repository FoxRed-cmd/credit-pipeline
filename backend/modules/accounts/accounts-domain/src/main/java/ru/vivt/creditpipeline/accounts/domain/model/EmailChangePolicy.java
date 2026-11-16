package ru.vivt.creditpipeline.accounts.domain.model;

import java.time.Duration;

/** Сроки смены почты из ADR 0023: ссылка из письма живёт сутки. */
public final class EmailChangePolicy {

    /** Ссылка подтверждения действует 24 часа. */
    public static final Duration TOKEN_TTL = Duration.ofHours(24);

    /** Длина адреса ограничена колонкой {@code accounts.users.email}. */
    public static final int MAX_EMAIL_LENGTH = 255;

    /** Энтропия токена из письма: 256 бит, перебирать их бессмысленно даже без хеша. */
    public static final int TOKEN_BYTES = 32;

    private EmailChangePolicy() {}
}
