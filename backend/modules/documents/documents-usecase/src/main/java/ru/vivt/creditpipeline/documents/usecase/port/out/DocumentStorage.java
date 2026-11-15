package ru.vivt.creditpipeline.documents.usecase.port.out;

/** Внешний шов хранилища: загрузка, чтение, удаление и presigned-ссылка. */
public interface DocumentStorage {

    void put(String key, byte[] content, String contentType);

    /** Читает объект целиком: нужен для копии документа профиля в заявку. */
    byte[] get(String key);

    void delete(String key);

    PresignedUrl presign(String key);
}
