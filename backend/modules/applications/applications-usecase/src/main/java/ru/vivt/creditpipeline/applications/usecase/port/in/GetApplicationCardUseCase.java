package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.usecase.result.ApplicationCard;

/** Входной порт сценария «карточка заявки с историей и доступными действиями». */
public interface GetApplicationCardUseCase {

    ApplicationCard get(long id);
}
