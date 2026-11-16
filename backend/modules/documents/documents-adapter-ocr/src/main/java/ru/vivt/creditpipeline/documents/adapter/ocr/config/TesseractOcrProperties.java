package ru.vivt.creditpipeline.documents.adapter.ocr.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки локального Tesseract. Бинарь есть только в образе бэкенда (Alpine-пакеты
 * {@code tesseract-ocr} и {@code tesseract-ocr-data-rus}/{@code -eng}), поэтому адаптер
 * не проверяет его на старте: отсутствие команды становится ошибкой распознавания.
 *
 * @param tesseractCommand команда запуска ({@code tesseract} из PATH в образе)
 * @param timeout          предел на один скан, чтобы зависший процесс не держал запрос
 */
@ConfigurationProperties("app.documents.ocr")
public record TesseractOcrProperties(String tesseractCommand, Duration timeout) {

    private static final String DEFAULT_COMMAND = "tesseract";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    public String commandOrDefault() {
        return tesseractCommand == null || tesseractCommand.isBlank() ? DEFAULT_COMMAND : tesseractCommand;
    }

    public Duration timeoutOrDefault() {
        return timeout == null || timeout.isZero() || timeout.isNegative() ? DEFAULT_TIMEOUT : timeout;
    }
}
