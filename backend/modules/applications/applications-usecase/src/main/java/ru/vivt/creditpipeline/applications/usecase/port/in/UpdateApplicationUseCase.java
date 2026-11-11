package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.command.UpdateApplicationCommand;

/** Входной порт сценария «изменить условия черновика». */
public interface UpdateApplicationUseCase {

    CreditApplication update(long id, UpdateApplicationCommand command);
}
