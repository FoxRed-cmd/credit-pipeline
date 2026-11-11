package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.result.MeView;
import ru.vivt.creditpipeline.core.domain.model.Client;

/** Входной порт текущего пользователя и профиля клиента. */
public interface MeUseCase {

    MeView currentUser();

    Client updateProfile(UpdateClientProfileCommand command);

    CurrentUser requireCurrentUser();
}
