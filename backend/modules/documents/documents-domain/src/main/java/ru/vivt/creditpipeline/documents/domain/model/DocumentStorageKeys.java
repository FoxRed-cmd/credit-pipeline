package ru.vivt.creditpipeline.documents.domain.model;

import java.util.UUID;

/**
 * Ключи объектов в MinIO. Формат одинаков для всех сценариев, чтобы адаптер хранилища
 * и проверки не расходились.
 */
public final class DocumentStorageKeys {

    public static String application(long applicationId, String extension) {
        return "applications/%d/%s.%s".formatted(applicationId, UUID.randomUUID(), extension);
    }

    public static String profile(long userId, String extension) {
        return "profiles/%d/%s.%s".formatted(userId, UUID.randomUUID(), extension);
    }

    private DocumentStorageKeys() {}
}
