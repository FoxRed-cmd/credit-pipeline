package ru.vivt.creditpipeline.documents.api.error;

/** Файл больше 10 МБ: API отвечает {@code 413 /errors/document-too-large}. */
public class DocumentTooLargeException extends RuntimeException {

    public DocumentTooLargeException() {
        super("Файл больше 10 МБ");
    }
}
