package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/** Входной порт сценария «отправить заявку на рассмотрение». */
public interface SubmitApplicationUseCase {

    CreditApplication submit(long id);
}
