package ru.vivt.creditpipeline.accounts.usecase.port.in;

import ru.vivt.creditpipeline.accounts.usecase.command.RequestEmailChangeCommand;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;

/** Запрос смены почты: step-up, проверка занятости и письмо со ссылкой (ADR 0023). */
public interface RequestEmailChange {

    PendingEmailChangeView request(RequestEmailChangeCommand command);
}
