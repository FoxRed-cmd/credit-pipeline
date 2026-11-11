package ru.vivt.creditpipeline.applications.api.model;

import java.util.List;

/** Русские названия типов документов для истории статусов и уведомлений. */
public final class DocumentTypeLabels {

    public static String russian(String code) {
        return switch (code) {
            case "PASSPORT" -> "паспорт";
            case "INCOME_PROOF" -> "подтверждение дохода";
            case "EMPLOYMENT_PROOF" -> "подтверждение занятости";
            case "OTHER" -> "дополнительный документ";
            default -> "документ";
        };
    }

    public static String list(List<String> codes) {
        return codes.stream()
                .map(DocumentTypeLabels::russian)
                .reduce((left, right) -> left + ", " + right)
                .orElse("документы");
    }

    private DocumentTypeLabels() {}
}
