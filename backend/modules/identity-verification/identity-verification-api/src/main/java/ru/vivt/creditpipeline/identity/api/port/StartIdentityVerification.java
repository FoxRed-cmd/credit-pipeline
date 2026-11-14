package ru.vivt.creditpipeline.identity.api.port;

import ru.vivt.creditpipeline.identity.api.model.IdentityChallenge;

/** Запуск подтверждения личности: свежий вход, проверка лимитов и отправка кода. */
public interface StartIdentityVerification {

    IdentityChallenge start(long applicationId, String ip);
}
