package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.result.MeView;

/** Входной порт сценария «кто я»: пользователь и его профиль. */
public interface GetCurrentUserUseCase {

    MeView currentUser();
}
