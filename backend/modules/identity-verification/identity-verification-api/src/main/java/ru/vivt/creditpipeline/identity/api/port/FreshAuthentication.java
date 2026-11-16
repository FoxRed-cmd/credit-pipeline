package ru.vivt.creditpipeline.identity.api.port;

import java.time.Instant;

/**
 * Свежесть входа для сценариев со step-up (ADR 0020, ADR 0023). Модуль подтверждения личности
 * владеет самим правилом (5 минут по {@code auth_time}), а соседние сценарии не дублируют срок
 * и текст ошибки: устаревший вход — {@code 409 /errors/reauthentication-required}.
 */
public interface FreshAuthentication {

    /** Проверяет, что вход был не раньше допустимого срока; иначе бросает ошибку повторного входа. */
    void requireFresh(Instant authenticatedAt);
}
