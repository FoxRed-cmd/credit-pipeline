package ru.vivt.creditpipeline.documents.adapter.storage.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки MinIO.
 *
 * @param endpoint       адрес S3 API изнутри приложения (в compose — {@code http://minio:9000})
 * @param publicEndpoint адрес для браузера; подпись считается по нему (снаружи — localhost:9000)
 * @param accessKey      логин MinIO
 * @param secretKey      пароль MinIO
 * @param bucket         бакет с документами
 * @param region         регион S3; задан явно, чтобы presign не ходил в публичный адрес за BucketLocation
 * @param presignedTtl   срок жизни presigned-ссылки
 */
@ConfigurationProperties("app.documents")
public record DocumentStorageProperties(
        String endpoint,
        String publicEndpoint,
        String accessKey,
        String secretKey,
        String bucket,
        String region,
        Duration presignedTtl) {}
