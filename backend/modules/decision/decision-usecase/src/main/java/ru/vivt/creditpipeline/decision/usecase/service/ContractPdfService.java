package ru.vivt.creditpipeline.decision.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.decision.api.error.ContractNotFoundException;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.port.ContractPdf;
import ru.vivt.creditpipeline.decision.api.port.ContractQuery;
import ru.vivt.creditpipeline.decision.domain.service.AnnuitySchedule;
import ru.vivt.creditpipeline.decision.usecase.port.out.ContractRenderer;
import ru.vivt.creditpipeline.decision.usecase.result.ContractDocument;

/**
 * Собирает договор для печати: условия — через {@link ContractQuery}, ФИО заёмщика — через
 * опубликованные контракты заявок и клиентов. График вычисляется по аннуитету, а не
 * читается из таблицы.
 */
@Service
@Transactional
public class ContractPdfService implements ContractPdf {

    private final ContractQuery contracts;
    private final ApplicationScoringView applications;
    private final ClientDirectory clients;
    private final ContractRenderer renderer;

    public ContractPdfService(
            ContractQuery contracts,
            ApplicationScoringView applications,
            ClientDirectory clients,
            ContractRenderer renderer) {
        this.contracts = contracts;
        this.applications = applications;
        this.clients = clients;
        this.renderer = renderer;
    }

    @Override
    public byte[] render(long applicationId) {
        ContractSummary contract =
                contracts.findByApplicationId(applicationId).orElseThrow(ContractNotFoundException::new);
        ApplicationFacts application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        ClientProfile client = clients.findById(application.clientId())
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет клиента %d".formatted(applicationId, application.clientId())));
        List<AnnuitySchedule.Installment> schedule = AnnuitySchedule.installments(
                contract.amount(), contract.termMonths(), contract.interestRate(), contract.firstPaymentDate());
        return renderer.render(new ContractDocument(contract, client.fullName(), schedule));
    }
}
