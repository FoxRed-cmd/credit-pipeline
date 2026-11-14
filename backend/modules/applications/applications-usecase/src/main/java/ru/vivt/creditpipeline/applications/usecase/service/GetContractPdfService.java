package ru.vivt.creditpipeline.applications.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetContractPdfUseCase;
import ru.vivt.creditpipeline.decision.api.port.ContractPdf;

/**
 * PDF договора доступен тому, кому видна заявка: клиенту — своя, специалисту и
 * администратору — любая, кроме черновика. Сами условия печатает модуль решений.
 */
@Service
@Transactional
public class GetContractPdfService implements GetContractPdfUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final ContractPdf contracts;

    public GetContractPdfService(
            CurrentUserQuery currentUserQuery, ApplicationAccessService access, ContractPdf contracts) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.contracts = contracts;
    }

    @Override
    public byte[] pdf(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireVisible(applicationId, account);
        return contracts.render(application.id());
    }
}
