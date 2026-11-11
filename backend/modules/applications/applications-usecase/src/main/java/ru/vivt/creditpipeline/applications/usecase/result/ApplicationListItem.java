package ru.vivt.creditpipeline.applications.usecase.result;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/** Строка реестра: заявка и имя клиента, полученное пакетно через {@code clients-api}. */
public record ApplicationListItem(CreditApplication application, String clientName) {}
