package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

/** Входной порт сценария «отправить заявку на рассмотрение». */
public interface SubmitApplicationUseCase {

    CreditApplication submit(long id);
}
