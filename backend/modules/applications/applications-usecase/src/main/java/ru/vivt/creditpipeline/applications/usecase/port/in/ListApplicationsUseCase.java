package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.usecase.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationPage;

/** Входной порт сценария «реестр заявок с учётом роли». */
public interface ListApplicationsUseCase {

    ApplicationPage list(ListApplicationsQuery query);
}
