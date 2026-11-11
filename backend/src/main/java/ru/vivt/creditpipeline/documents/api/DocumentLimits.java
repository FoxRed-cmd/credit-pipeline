package ru.vivt.creditpipeline.documents.api;

/** Ограничения на файл документа, общие для API и проверок. */
public final class DocumentLimits {

    /** Максимальный размер документа — 10 МБ (спека 02, таблица application_documents). */
    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;

    private DocumentLimits() {}
}
