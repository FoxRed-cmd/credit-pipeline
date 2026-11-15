package ru.vivt.creditpipeline.applications.api.port;

import java.util.List;

/**
 * Комплектность пакета документов заявки. Порт реализует модуль документов: заявка не
 * знает ни про MinIO, ни про таблицу {@code documents.application_documents}.
 */
public interface ApplicationDocumentPackage {

    /**
     * Типы обязательных документов, которых не хватает заявке. Пустой список означает,
     * что пакет полон и заявку можно отправлять.
     */
    List<String> missingTypes(long applicationId);
}
