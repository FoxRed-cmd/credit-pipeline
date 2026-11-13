package ru.vivt.creditpipeline.documents.api.model;

/**
 * Итог автопроверки пакета. Активность возвращает состояние, а не факт выполнения:
 * повторный вызов после коммита читает текущий статус заявки и возвращает тот же результат.
 */
public enum DocumentCheckResult {
    /** Пакет полон, заявка перешла в {@code SCORING} (или уже прошла дальше). */
    COMPLETE,

    /** Пакет неполон, заявка ждёт загрузки документов в {@code NEEDS_DOCUMENTS}. */
    NEEDS_DOCUMENTS
}
