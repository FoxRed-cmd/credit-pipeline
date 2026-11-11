/**
 * Публичные интерфейсы ядра: фасады {@code CreditApplicationService} и {@code MeService}
 * вместе с типом учётной записи {@link ru.vivt.creditpipeline.core.api.UserAccount}.
 *
 * <p>Другие модули и web-слой зависят от этого пакета, а реализации лежат в
 * {@link ru.vivt.creditpipeline.core.internal}. Это шов из ADR 0013: интерфейс — на границе,
 * конкретный класс — внутри модуля.
 */
@org.springframework.modulith.NamedInterface("api")
package ru.vivt.creditpipeline.core.api;
