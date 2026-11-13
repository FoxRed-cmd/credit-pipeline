package ru.vivt.creditpipeline.documents.usecase.port.in;

import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;

/** Автопроверка пакета после отправки заявки: двигает заявку через {@code ApplicationDocumentFlow}. */
public interface CheckDocumentPackage {

    /**
     * Проверяет пакет и возвращает состояние заявки. Повторный вызов после коммита
     * идемпотентен: статус уже не {@code SUBMITTED}/{@code DOCUMENT_CHECK}, поэтому
     * второй переход не создаётся.
     */
    DocumentCheckResult check(long applicationId);
}
