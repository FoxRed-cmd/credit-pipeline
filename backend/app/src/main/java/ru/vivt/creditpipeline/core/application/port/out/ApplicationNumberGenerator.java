package ru.vivt.creditpipeline.core.application.port.out;

/** Исходящий порт генератора номеров заявок. */
public interface ApplicationNumberGenerator {

    String next();
}
