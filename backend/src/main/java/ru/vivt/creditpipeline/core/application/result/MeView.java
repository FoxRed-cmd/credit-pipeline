package ru.vivt.creditpipeline.core.application.result;

import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.Employee;

/** «Кто я»: пользователь и один из профилей. */
public record MeView(CurrentUser user, Client client, Employee employee) {}
