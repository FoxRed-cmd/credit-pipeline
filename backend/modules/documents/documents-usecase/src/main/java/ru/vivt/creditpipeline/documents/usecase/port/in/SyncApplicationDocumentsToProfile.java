package ru.vivt.creditpipeline.documents.usecase.port.in;

import ru.vivt.creditpipeline.documents.usecase.result.DocumentSyncResult;

/**
 * Перенос документов заявки в личную библиотеку клиента (ADR 0024). Вызывается при подаче
 * заявки и сразу при загрузке, пока банк ждёт документы. Идентичные файлы не дублируются,
 * поэтому повторный вызов безопасен.
 */
public interface SyncApplicationDocumentsToProfile {

    /**
     * Копирует в библиотеку владельца все документы заявки без ссылки на профильный оригинал
     * и проставляет им эту ссылку. При привязке уже существующего файла новый документ не
     * создаётся.
     */
    DocumentSyncResult sync(long applicationId);
}
