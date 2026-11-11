package ru.vivt.creditpipeline.documents.internal.validation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.DocumentType;

/**
 * Правило комплектности пакета: для запуска конвейера нужны паспорт, подтверждение дохода
 * и подтверждение занятости. {@code OTHER} — дополнительный документ и полноту не меняет.
 */
@Component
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
}
