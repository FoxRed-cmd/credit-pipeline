/**
 * Доменные ошибки ядра, которые web-слой переводит в {@code ProblemDetail}.
 *
 * <p>Ошибки заявки ({@code 404 not-found}, {@code 409 invalid-status-transition},
 * {@code 409 borrower-profile-required}) переехали в {@code applications-api}; здесь остаются
 * ошибки, которые ещё не разъехались по модулям.
 */
package ru.vivt.creditpipeline.core.error;
