package ru.vivt.creditpipeline.identity.domain.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HMAC-SHA256 от кода и соли с серверным секретом. Секрет не хранится в БД, поэтому
 * перебор миллиона шестизначных кодов по дампу без него бесполезен.
 */
public final class IdentityCodeHasher {

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;

    public IdentityCodeHasher(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Секрет HMAC для OTP не задан");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String hash(String code, String salt) {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(salt, "salt");
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            byte[] digest = mac.doFinal((salt + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 недоступен", exception);
        }
    }

    public boolean matches(String code, String salt, String expectedHash) {
        if (expectedHash == null) {
            return false;
        }
        byte[] actual = hash(code, salt).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actual, expectedHash.getBytes(StandardCharsets.US_ASCII));
    }
}
