package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/** Аварийная выдача кредита специалистом: {@code CONTRACT_SIGNED → ISSUED}. */
public interface IssueApplicationUseCase {

    CreditApplication issue(long applicationId);
}
