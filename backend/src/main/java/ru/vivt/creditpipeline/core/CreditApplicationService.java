package ru.vivt.creditpipeline.core;

import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;

/** Заявки клиента и их состояние. */
public interface CreditApplicationService {

    /** Создать черновик заявки; требует заполненного профиля клиента. */
    ApplicationDto createApplication(CreateApplicationRequest request);
}
