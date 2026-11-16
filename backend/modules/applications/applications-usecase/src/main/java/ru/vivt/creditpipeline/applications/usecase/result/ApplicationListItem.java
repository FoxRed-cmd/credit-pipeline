package ru.vivt.creditpipeline.applications.usecase.result;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/**
 * Строка реестра: заявка, имя клиента из {@code clients-api}, признак заполненной анкеты
 * и отметка проверки документов для подписи под именем клиента.
 * {@code documentsCurrent} — актуальны ли документы сейчас (ADR 0024).
 */
public record ApplicationListItem(
        CreditApplication application,
        String clientName,
        boolean hasBorrowerProfile,
        OffsetDateTime documentsVerifiedAt,
        boolean documentsCurrent) {}
