package ru.vivt.creditpipeline.documents.usecase.port.out;

import java.util.List;

/**
 * Внешний шов распознавания паспорта. Реализация работает офлайн: скан не покидает
 * приложение. Ошибка чтения или отсутствие движка — {@code PassportNotRecognizedException},
 * чтобы сценарий отвечал {@code 422}, а не {@code 500}.
 */
public interface PassportOcr {

    /**
     * Читает текст со скана.
     *
     * @return строки сверху вниз; пустой список означает, что текста не видно
     */
    List<String> readText(byte[] content);
}
