package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.util.List;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/**
 * Страница заявок из хранилища: только доменные строки и метаданные. Имя клиента
 * подставляет сценарий пакетным запросом через {@code clients-api}.
 */
public record ApplicationRows(
        List<CreditApplication> content, int page, int size, long totalElements, int totalPages) {}
