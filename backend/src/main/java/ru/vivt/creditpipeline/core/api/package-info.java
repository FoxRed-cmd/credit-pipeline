/**
 * Публичный контракт ядра, видимый другим модулям: общие правила выбора роли.
 *
 * <p>Входные порты приложения живут в {@code application.port.in} и через
 * {@code @NamedInterface} наружу не открываются: web-адаптер — часть того же модуля.
 */
@org.springframework.modulith.NamedInterface("api")
package ru.vivt.creditpipeline.core.api;
