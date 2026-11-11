package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.usecase.command.UpsertBorrowerProfileCommand;

/** Входной порт сценария «создать или изменить анкету заёмщика». */
public interface UpsertBorrowerProfileUseCase {

    BorrowerProfile upsert(long id, UpsertBorrowerProfileCommand command);
}
