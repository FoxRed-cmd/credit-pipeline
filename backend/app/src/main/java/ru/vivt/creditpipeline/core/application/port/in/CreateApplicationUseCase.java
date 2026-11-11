package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

/** Входной порт сценария «создать черновик заявки». */
public interface CreateApplicationUseCase {

    CreditApplication create(CreateApplicationCommand command);
}
