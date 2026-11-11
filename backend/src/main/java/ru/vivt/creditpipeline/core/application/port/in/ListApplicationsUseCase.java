package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;

/** Входной порт сценария «реестр заявок с учётом роли». */
public interface ListApplicationsUseCase {

    ApplicationPage list(ListApplicationsQuery query);
}
