package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;

/** Входной порт сценария «создать или изменить анкету заёмщика». */
public interface UpsertBorrowerProfileUseCase {

    BorrowerProfile upsert(long id, UpsertBorrowerProfileCommand command);
}
