package ru.vivt.creditpipeline.decision.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.domain.service.AnnuitySchedule;

/** Всё, что нужно для печати договора: условия, заёмщик и график платежей. */
public record ContractDocument(
        ContractSummary contract, String borrowerName, List<AnnuitySchedule.Installment> schedule) {}
