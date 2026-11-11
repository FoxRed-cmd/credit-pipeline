package ru.vivt.creditpipeline.applications.usecase.port.out;

/** Исходящий порт генератора номеров заявок. */
public interface ApplicationNumberGenerator {

    String next();
}
