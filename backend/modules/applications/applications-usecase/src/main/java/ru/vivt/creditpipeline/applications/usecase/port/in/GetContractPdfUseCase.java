package ru.vivt.creditpipeline.applications.usecase.port.in;

/** PDF договора для карточки заявки; видимость заявки проверяется до печати. */
public interface GetContractPdfUseCase {

    byte[] pdf(long applicationId);
}
