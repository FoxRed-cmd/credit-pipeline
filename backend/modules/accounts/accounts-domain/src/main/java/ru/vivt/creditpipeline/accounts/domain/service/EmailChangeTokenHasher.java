package ru.vivt.creditpipeline.accounts.domain.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HMAC-SHA256 от токена из письма с серверным секретом. В таблице ожиданий лежит только хеш:
 * дамп базы не даёт действующей ссылки на смену почты, а без секрета хеш не подделать.
 * Токен случайный (256 бит), поэтому соль не нужна — в отличие от шестизначного OTP.
 */
public final class EmailChangeTokenHasher {

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;

    public EmailChangeTokenHasher(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Секрет HMAC для смены почты не задан");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String hash(String token) {
        Objects.requireNonNull(token, "token");
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            byte[] digest = mac.doFinal(("email-change:" + token).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 недоступен", exception);
        }
    }

    public boolean matches(String token, String expectedHash) {
        if (expectedHash == null) {
            return false;
        }
        byte[] actual = hash(token).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actual, expectedHash.getBytes(StandardCharsets.US_ASCII));
    }
}
