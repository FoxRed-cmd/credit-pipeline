package ru.vivt.creditpipeline.applications.usecase.result;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/**
 * Строка реестра: заявка, имя клиента из {@code clients-api} и признак заполненной анкеты,
 * который задаёт подпись действия у черновика.
 */
public record ApplicationListItem(CreditApplication application, String clientName, boolean hasBorrowerProfile) {}
