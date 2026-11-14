package ru.vivt.creditpipeline.decision.adapter.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.domain.service.AnnuitySchedule;
import ru.vivt.creditpipeline.decision.usecase.port.out.ContractRenderer;
import ru.vivt.creditpipeline.decision.usecase.result.ContractDocument;

/**
 * Печать договора на OpenPDF. Шрифт Liberation Sans из {@code openpdf-fonts-extra} нужен,
 * чтобы PDF содержал кириллицу: базовые Type1-шрифты её не кодируют.
 */
@Component
public class OpenPdfContractRenderer implements ContractRenderer {

    private static final String FONT_RESOURCE = "liberation/LiberationSans-Regular.ttf";
    private static final String BOLD_FONT_RESOURCE = "liberation/LiberationSans-Bold.ttf";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Locale RUSSIAN = Locale.forLanguageTag("ru-RU");
    private static final float[] SCHEDULE_WIDTHS = {28f, 68f, 82f, 82f, 66f, 82f};

    @Override
    public byte[] render(ContractDocument document) {
        try {
            return toPdf(document);
        } catch (DocumentException | java.io.IOException exception) {
            throw new IllegalStateException("Не удалось собрать PDF договора", exception);
        }
    }

    private static byte[] toPdf(ContractDocument document) throws DocumentException, java.io.IOException {
        BaseFont base = BaseFont.createFont(FONT_RESOURCE, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        BaseFont bold = BaseFont.createFont(BOLD_FONT_RESOURCE, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        Font title = new Font(bold, 15);
        Font heading = new Font(bold, 11);
        Font body = new Font(base, 10);
        Font small = new Font(base, 8);
        ContractSummary contract = document.contract();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document pdf = new Document(PageSize.A4, 48, 48, 48, 48);
        PdfWriter.getInstance(pdf, output);
        pdf.open();

        Paragraph header = new Paragraph("КРЕДИТНЫЙ ДОГОВОР № " + contract.contractNumber(), title);
        header.setAlignment(Element.ALIGN_CENTER);
        pdf.add(header);
        pdf.add(new Paragraph("г. Москва · " + DATE.format(contract.createdAt().toLocalDate()), body));
        pdf.add(new Paragraph(" ", body));

        pdf.add(new Paragraph(
                "Банк «Кредитный конвейер» и заёмщик %s заключили настоящий договор о предоставлении "
                                .formatted(document.borrowerName())
                        + "потребительского кредита на условиях, указанных ниже.",
                body));
        pdf.add(new Paragraph(" ", body));

        pdf.add(new Paragraph("1. Условия договора", heading));
        pdf.add(new Paragraph("Сумма кредита: %s руб.".formatted(money(contract.amount())), body));
        pdf.add(new Paragraph("Срок кредита: %d мес.".formatted(contract.termMonths()), body));
        pdf.add(new Paragraph("Процентная ставка: %s %% годовых.".formatted(contract.interestRate()), body));
        pdf.add(new Paragraph("Ежемесячный платёж: %s руб.".formatted(money(contract.monthlyPayment())), body));
        pdf.add(new Paragraph(
                "Первый платёж: %s, далее — ежемесячно в ту же дату."
                        .formatted(DATE.format(contract.firstPaymentDate())),
                body));
        pdf.add(new Paragraph(" ", body));

        pdf.add(new Paragraph("2. График платежей", heading));
        pdf.add(schedule(document, small));
        pdf.add(new Paragraph(" ", body));

        pdf.add(new Paragraph("3. Подписи сторон", heading));
        pdf.add(new Paragraph("Заёмщик: %s".formatted(document.borrowerName()), body));
        pdf.add(new Paragraph(
                "Подпись заёмщика: %s"
                        .formatted(contract.signedAt() == null ? "________________" : "подписано электронно"),
                body));
        pdf.add(new Paragraph("Кредитор: ________________", body));

        pdf.close();
        return output.toByteArray();
    }

    private static PdfPTable schedule(ContractDocument document, Font small) {
        PdfPTable table = new PdfPTable(SCHEDULE_WIDTHS);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        headerCell(table, "№", small);
        headerCell(table, "Дата", small);
        headerCell(table, "Платёж, руб.", small);
        headerCell(table, "Основной долг", small);
        headerCell(table, "Проценты", small);
        headerCell(table, "Остаток", small);
        for (AnnuitySchedule.Installment installment : document.schedule()) {
            cell(table, Integer.toString(installment.number()), small);
            cell(table, DATE.format(installment.date()), small);
            cell(table, money(installment.payment()), small);
            cell(table, money(installment.principal()), small);
            cell(table, money(installment.interest()), small);
            cell(table, money(installment.remaining()), small);
        }
        return table;
    }

    private static void headerCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setGrayFill(0.9f);
        table.addCell(cell);
    }

    private static void cell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(cell);
    }

    private static String money(BigDecimal amount) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(RUSSIAN));
        return format.format(amount).replace('\u00A0', ' ').replace('\u202F', ' ');
    }
}
