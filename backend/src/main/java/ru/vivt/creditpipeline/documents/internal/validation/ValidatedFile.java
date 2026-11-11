package ru.vivt.creditpipeline.documents.internal.validation;

/** Файл, прошедший проверку размера и типа; готов к записи в хранилище. */
public record ValidatedFile(String fileName, String mimeType, String extension, long sizeBytes) {}
