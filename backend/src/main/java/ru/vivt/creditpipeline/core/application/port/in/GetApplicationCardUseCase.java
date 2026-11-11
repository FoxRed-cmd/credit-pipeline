package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.result.ApplicationCard;

/** Входной порт сценария «карточка заявки с историей и доступными действиями». */
public interface GetApplicationCardUseCase {

    ApplicationCard get(long id);
}
