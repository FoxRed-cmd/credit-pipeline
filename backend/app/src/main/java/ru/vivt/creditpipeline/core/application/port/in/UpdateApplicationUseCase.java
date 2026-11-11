package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

/** Входной порт сценария «изменить условия черновика». */
public interface UpdateApplicationUseCase {

    CreditApplication update(long id, UpdateApplicationCommand command);
}
