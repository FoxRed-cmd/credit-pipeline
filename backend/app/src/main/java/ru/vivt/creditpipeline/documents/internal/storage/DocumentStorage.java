package ru.vivt.creditpipeline.documents.internal.storage;

/** Внешний шов хранилища: загрузка, удаление и presigned-ссылка. */
public interface DocumentStorage {

    void put(String key, byte[] content, String contentType);

    void delete(String key);

    PresignedUrl presign(String key);
}
