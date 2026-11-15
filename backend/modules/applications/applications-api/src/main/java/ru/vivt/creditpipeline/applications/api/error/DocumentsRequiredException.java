package ru.vivt.creditpipeline.applications.api.error;

import java.util.List;
import ru.vivt.creditpipeline.applications.api.model.DocumentTypeLabels;

/**
 * Отправка заявки без полного пакета документов запрещена: клиент заполняет документы
 * до отправки, а не догружает их после запроса банка.
 * API отвечает {@code 409 /errors/documents-required}.
 */
public class DocumentsRequiredException extends RuntimeException {

    private final List<String> missingTypes;

    public DocumentsRequiredException(List<String> missingTypes) {
        super("Не хватает документов: " + DocumentTypeLabels.list(missingTypes)
                + ". Загрузите их в профиль или приложите к заявке");
        this.missingTypes = List.copyOf(missingTypes);
    }

    public List<String> missingTypes() {
        return missingTypes;
    }
}
