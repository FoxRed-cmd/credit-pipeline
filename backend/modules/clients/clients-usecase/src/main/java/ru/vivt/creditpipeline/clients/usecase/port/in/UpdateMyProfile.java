package ru.vivt.creditpipeline.clients.usecase.port.in;

import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.command.UpdateClientProfileCommand;

/** Входной порт сценария «заполнить или изменить профиль клиента». */
public interface UpdateMyProfile {

    Client updateProfile(UpdateClientProfileCommand command);
}
