package ru.vivt.creditpipeline.notifications.usecase.port.in;

/** Входной порт шедуллера транзакционных писем: одна пачка готовых заданий. */
public interface DispatchTransactionalEmails {

    /** Отправляет пачку и возвращает число писем, принятых SMTP. */
    int dispatchBatch();
}
