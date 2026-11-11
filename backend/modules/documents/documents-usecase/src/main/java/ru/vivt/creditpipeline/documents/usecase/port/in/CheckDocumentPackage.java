package ru.vivt.creditpipeline.documents.usecase.port.in;

/** Автопроверка пакета после отправки заявки: двигает заявку через {@code ApplicationDocumentFlow}. */
public interface CheckDocumentPackage {

    void check(long applicationId);
}
