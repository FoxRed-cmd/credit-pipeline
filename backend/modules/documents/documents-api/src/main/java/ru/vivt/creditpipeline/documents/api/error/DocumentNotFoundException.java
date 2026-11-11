package ru.vivt.creditpipeline.documents.api.error;

/** Документ не найден или принадлежит другой заявке: {@code 404 /errors/not-found}. */
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException() {
        super("Документ не найден");
    }
}
