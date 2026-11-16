package ru.vivt.creditpipeline.notifications.usecase.command;

import java.util.Map;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;

/** Получатель, шаблон и переменные шаблона транзакционного письма. */
public record SendTransactionalEmailCommand(
        String recipient, TransactionalEmailTemplate template, Map<String, String> parameters) {}
