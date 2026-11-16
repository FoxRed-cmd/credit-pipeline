package ru.vivt.creditpipeline.applications.api.port;

import java.util.List;

/**
 * Системные шаги конвейера, которые запускает модуль документов.
 *
 * <p>Модуль заявок сам решает, какой переход допустим: спутник сообщает только факт проверки
 * пакета и список недостающих типов. Все методы предполагают уже открытую транзакцию
 * сценария; если заявка не в ожидаемом статусе, шаг молча пропускается.
 */
public interface ApplicationDocumentFlow {

    /**
     * Проверяет, что текущий пользователь — клиент-владелец заявки, и что загрузка
     * разрешена в её статусе. Возвращает id пользователя для {@code uploaded_by}.
     */
    long requireUploadAllowed(long applicationId);

    /** Проверяет, что текущий пользователь — владелец, а статус допускает удаление. */
    void requireDeleteAllowed(long applicationId);

    /** Проверяет видимость заявки: владелец-клиент или сотрудник. */
    void requireVisible(long applicationId);

    /** {@code SUBMITTED → DOCUMENT_CHECK}: заявка отправлена, начинается проверка пакета. */
    void startDocumentCheck(long applicationId);

    /**
     * Итог автопроверки в {@code DOCUMENT_CHECK}: полный пакет запускает скоринг,
     * неполный переводит заявку в {@code NEEDS_DOCUMENTS} и публикует запрос документов.
     */
    void finishDocumentCheck(long applicationId, List<String> missingTypes);

    /**
     * Реакция на загрузку документа. Если заявка ждёт документы и пакет стал полным,
     * ядро само выполняет {@code resubmit} и продолжает конвейер.
     */
    void documentUploaded(long applicationId, boolean packageComplete);

    /**
     * Заявка ждёт документы ({@code NEEDS_DOCUMENTS}): загруженный файл сразу попадает
     * и в личную библиотеку клиента (ADR 0024).
     */
    boolean awaitingDocuments(long applicationId);

    /**
     * Владелец заявки — клиент, в чью библиотеку переносятся документы. Проверка текущего
     * пользователя не нужна: сценарий вызывается из события подачи, а не из запроса клиента.
     */
    long requireOwnerUserId(long applicationId);
}
