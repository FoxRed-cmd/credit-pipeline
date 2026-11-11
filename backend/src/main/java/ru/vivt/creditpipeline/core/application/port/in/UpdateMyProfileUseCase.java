package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.core.domain.model.Client;

/** Входной порт сценария «заполнить или изменить профиль клиента». */
public interface UpdateMyProfileUseCase {

    Client updateProfile(UpdateClientProfileCommand command);
}
