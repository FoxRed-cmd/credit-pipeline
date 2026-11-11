package ru.vivt.creditpipeline.documents.api.error;

/** Содержимое не PDF/JPEG/PNG: API отвечает {@code 415 /errors/unsupported-media-type}. */
public class UnsupportedMediaTypeException extends RuntimeException {

    public UnsupportedMediaTypeException() {
        super("Поддерживаются только PDF, JPEG и PNG");
    }
}
