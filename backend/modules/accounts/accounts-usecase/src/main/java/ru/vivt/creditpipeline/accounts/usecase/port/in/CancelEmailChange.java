package ru.vivt.creditpipeline.accounts.usecase.port.in;

/** Отмена ожидающей смены почты. Идемпотентна: отменять нечего — тоже успех. */
public interface CancelEmailChange {

    void cancel();
}
