package ru.vivt.creditpipeline.documents.domain.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Хеш содержимого файла: изменение набора документов сравнивается по байтам, а не по имени
 * (ADR 0024). SHA-256 не зависит от имени файла и MIME-типа, поэтому повторная загрузка того же
 * файла под другим именем изменением не считается.
 *
 * <p>Класс без Spring: домен остаётся чистым.
 */
public final class ContentHash {

    private ContentHash() {}

    /** SHA-256 в нижнем регистре, 64 символа: столько же хранит {@code content_sha256}. */
    public static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен в этой JVM", e);
        }
    }
}
