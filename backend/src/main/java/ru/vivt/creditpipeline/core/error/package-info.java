/**
 * Доменные ошибки ядра, которые web-слой переводит в {@code ProblemDetail}.
 *
 * <p>Исключения лежат отдельным пакетом, а не в корне модуля: по ним видно контракт ошибок
 * (409 {@code invalid-status-transition}, 409 {@code borrower-profile-required},
 * 404 {@code not-found}) и их не приходится искать среди сущностей и сервисов.
 */
@org.springframework.modulith.NamedInterface("error")
package ru.vivt.creditpipeline.core.error;
