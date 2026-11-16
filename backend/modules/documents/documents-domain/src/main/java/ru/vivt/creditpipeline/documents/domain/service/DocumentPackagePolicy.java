package ru.vivt.creditpipeline.documents.domain.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

/**
 * Правило комплектности пакета: для запуска конвейера нужны паспорт, подтверждение дохода
 * и подтверждение занятости. {@code OTHER} — дополнительный документ и полноту не меняет.
 *
 * <p>Класс без Spring: сценарии создают его сами, домен остаётся чистым.
 */
public class DocumentPackagePolicy {

    private static final List<DocumentType> REQUIRED =
            List.of(DocumentType.PASSPORT, DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF);

    public List<DocumentType> missing(Collection<DocumentType> present) {
        List<DocumentType> missing = new ArrayList<>();
        for (DocumentType type : REQUIRED) {
            if (!present.contains(type)) {
                missing.add(type);
            }
        }
        return List.copyOf(missing);
    }

    public boolean isComplete(Collection<DocumentType> present) {
        return present.containsAll(REQUIRED);
    }

    /** Обязательный тип: его добавление, удаление и замена меняют набор (ADR 0024). */
    public static boolean isRequired(DocumentType type) {
        return REQUIRED.contains(type);
    }
}
