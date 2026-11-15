package ru.vivt.creditpipeline.documents.adapter.storage;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.documents.adapter.storage.config.DocumentStorageProperties;
import ru.vivt.creditpipeline.documents.api.error.DocumentStorageException;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentStorage;
import ru.vivt.creditpipeline.documents.usecase.port.out.PresignedUrl;

/**
 * S3-адаптер MinIO. Объекты кладёт клиент с внутренним адресом, а presigned-ссылки
 * подписывает клиент с публичным: подпись AWS SigV4 включает хост, поэтому подменить его
 * после подписания нельзя.
 */
@Component
public class MinioDocumentStorage implements DocumentStorage {

    private final MinioClient client;
    private final MinioClient publicClient;
    private final DocumentStorageProperties properties;
    private final Clock clock;

    public MinioDocumentStorage(DocumentStorageProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.client = MinioClient.builder()
                .endpoint(properties.endpoint())
                .region(properties.region())
                .credentials(properties.accessKey(), properties.secretKey())
                .build();
        String publicEndpoint = properties.publicEndpoint() == null
                        || properties.publicEndpoint().isBlank()
                ? properties.endpoint()
                : properties.publicEndpoint();
        this.publicClient = MinioClient.builder()
                .endpoint(publicEndpoint)
                .region(properties.region())
                .credentials(properties.accessKey(), properties.secretKey())
                .build();
    }

    @PostConstruct
    void ensureBucket() {
        try {
            boolean exists = client.bucketExists(
                    BucketExistsArgs.builder().bucket(properties.bucket()).build());
            if (!exists) {
                client.makeBucket(
                        MakeBucketArgs.builder().bucket(properties.bucket()).build());
            }
        } catch (Exception exception) {
            throw new DocumentStorageException("Не удалось подготовить бакет " + properties.bucket(), exception);
        }
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        try {
            client.putObject(PutObjectArgs.builder().bucket(properties.bucket()).object(key).stream(
                            new ByteArrayInputStream(content), content.length, -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception exception) {
            throw new DocumentStorageException("Не удалось сохранить документ", exception);
        }
    }

    @Override
    public byte[] get(String key) {
        try (GetObjectResponse response = client.getObject(
                GetObjectArgs.builder().bucket(properties.bucket()).object(key).build())) {
            return response.readAllBytes();
        } catch (Exception exception) {
            throw new DocumentStorageException("Не удалось прочитать документ", exception);
        }
    }

    @Override
    public void delete(String key) {
        try {
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.bucket())
                    .object(key)
                    .build());
        } catch (Exception exception) {
            throw new DocumentStorageException("Не удалось удалить документ", exception);
        }
    }

    @Override
    public PresignedUrl presign(String key) {
        try {
            String url = publicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(properties.bucket())
                    .object(key)
                    .expiry((int) properties.presignedTtl().toSeconds(), TimeUnit.SECONDS)
                    .build());
            return new PresignedUrl(url, OffsetDateTime.now(clock).plus(properties.presignedTtl()));
        } catch (Exception exception) {
            throw new DocumentStorageException("Не удалось подписать ссылку на документ", exception);
        }
    }
}
