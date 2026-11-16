package ru.vivt.creditpipeline.documents.usecase.result;

import java.util.Map;

/**
 * Итог переноса документов заявки в библиотеку: сколько новых файлов появилось и какие
 * документы заявки получили ссылку на профильный оригинал.
 *
 * <p>Карта нужна вызывающему сценарию загрузки: он возвращает клиенту документ уже со
 * ссылкой, не перечитывая строку из базы.
 */
public record DocumentSyncResult(int addedToLibrary, Map<Long, Long> linkedDocuments) {

    public static DocumentSyncResult empty() {
        return new DocumentSyncResult(0, Map.of());
    }

    /** Идентификатор профильного оригинала для документа заявки или {@code null}. */
    public Long profileDocumentIdOf(long applicationDocumentId) {
        return linkedDocuments.get(applicationDocumentId);
    }
}
