package ru.vivt.creditpipeline.applications.api.port;

import ru.vivt.creditpipeline.applications.api.model.ManualDecision;

/**
 * Переходы, которые инициирует специалист в очереди исключений (спека 01 §3.1). Модуль
 * заявок сам проверяет допустимость перехода, пишет историю статусов, выставляет срок
 * действия одобрения и публикует события; вызывающий модуль выполняет свой шаг — расчёт
 * скоринга или сохранение кредитного решения.
 */
public interface OfficerReviewFlow {

    /**
     * {@code UNDER_REVIEW → SCORING} перед пересчётом скоринга. Вне {@code UNDER_REVIEW}
     * переход недопустим.
     */
    void beginScoringRerun(long applicationId);

    /**
     * {@code UNDER_REVIEW → APPROVED} или {@code REJECTED}. При одобрении пакет документов
     * клиента помечается проверенным, а договор формируется подписчиком события.
     */
    void applyManualDecision(long applicationId, ManualDecision decision);
}
