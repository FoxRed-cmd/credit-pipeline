package ru.vivt.creditpipeline.core.api;

import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationStatus;
import ru.vivt.creditpipeline.api.model.ApplicationsListApplications200Response;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;

/** Заявки клиента, анкета заёмщика и их состояние. */
public interface CreditApplicationService {

    /** Создать черновик заявки; требует заполненного профиля клиента. */
    ApplicationDto createApplication(CreateApplicationRequest request);

    /** Реестр заявок с учётом роли: клиент видит свои, сотрудники — всё, кроме DRAFT. */
    ApplicationsListApplications200Response listApplications(
            int page, int size, String sort, String scope, ApplicationStatus status);

    /** Карточка заявки с историей и доступными действиями; чужая заявка — 404. */
    ApplicationCardDto getApplication(long id);

    /** Изменить условия черновика; после отправки правка запрещена. */
    ApplicationDto updateApplication(long id, UpdateApplicationRequest request);

    /** Создать или обновить анкету заёмщика; только в DRAFT. */
    BorrowerProfileDto upsertBorrowerProfile(long id, UpsertBorrowerProfileRequest request);

    /** Отправить заявку: DRAFT → SUBMITTED, требует анкету заёмщика. */
    ApplicationDto submitApplication(long id);
}
