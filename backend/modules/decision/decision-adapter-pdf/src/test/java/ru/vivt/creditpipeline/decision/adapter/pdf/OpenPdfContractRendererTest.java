package ru.vivt.creditpipeline.decision.adapter.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.domain.service.AnnuitySchedule;
import ru.vivt.creditpipeline.decision.usecase.result.ContractDocument;

/** PDF договора: кириллица, реквизиты и график платежей реально попадают в документ. */
class OpenPdfContractRendererTest {

    private static final ContractSummary CONTRACT = new ContractSummary(
            10L,
            42L,
            "ДК-2026-000007",
            new BigDecimal("450000.00"),
            36,
            new BigDecimal("18.50"),
            new BigDecimal("16381.67"),
            LocalDate.of(2026, 12, 24),
            OffsetDateTime.of(2026, 11, 24, 12, 0, 0, 0, ZoneOffset.UTC),
            null);

    @Test
    void pdfContainsContractTermsBorrowerAndSchedule() throws Exception {
        List<AnnuitySchedule.Installment> schedule = AnnuitySchedule.installments(
                CONTRACT.amount(), CONTRACT.termMonths(), CONTRACT.interestRate(), CONTRACT.firstPaymentDate());

        byte[] pdf = new OpenPdfContractRenderer()
                .render(new ContractDocument(CONTRACT, "Блинов Кирилл Дмитриевич", schedule));

        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        String text = new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);
        assertThat(text).contains("КРЕДИТНЫЙ ДОГОВОР № ДК-2026-000007");
        assertThat(text).contains("Блинов Кирилл Дмитриевич");
        assertThat(text).contains("450 000,00");
        assertThat(text).contains("График платежей");
    }
}
