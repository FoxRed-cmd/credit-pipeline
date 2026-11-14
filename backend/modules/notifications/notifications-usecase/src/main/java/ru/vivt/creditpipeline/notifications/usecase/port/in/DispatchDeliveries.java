package ru.vivt.creditpipeline.notifications.usecase.port.in;

/** Входной порт шедуллера outbox: одна пачка готовых доставок. */
public interface DispatchDeliveries {

    /** Отправляет пачку и возвращает число писем, принятых SMTP. */
    int dispatchBatch();
}
