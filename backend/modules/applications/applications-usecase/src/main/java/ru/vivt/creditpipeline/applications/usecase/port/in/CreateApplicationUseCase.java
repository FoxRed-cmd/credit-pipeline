package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.command.CreateApplicationCommand;

/** Входной порт сценария «создать черновик заявки». */
public interface CreateApplicationUseCase {

    CreditApplication create(CreateApplicationCommand command);
}
