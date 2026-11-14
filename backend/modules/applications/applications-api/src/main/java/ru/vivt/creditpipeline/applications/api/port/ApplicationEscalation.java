package ru.vivt.creditpipeline.applications.api.port;

import ru.vivt.creditpipeline.applications.api.model.EscalationOutcome;

/**
 * Системный переход {@code ESCALATE} после технического сбоя шага конвейера (спека 01
 * §3.1, ADR 0018 §5). Заявка из {@code DOCUMENT_CHECK} или {@code SCORING} уходит в
 * {@code UNDER_REVIEW}, где решение принимает специалист.
 */
public interface ApplicationEscalation {

    /**
     * Переводит заявку в очередь исключений и пишет причину в историю и аудит. {@code step}
     * — внутренний код шага конвейера (например, {@code runScoring}), а не текст исключения
     * и не данные клиента: стектрейсы и ПД в причинах не сохраняются.
     *
     * <p>Возвращает состояние, а не факт выполнения: повтор после коммита идемпотентен.
     * Заявка, уже находящаяся в {@code UNDER_REVIEW}, даёт {@code ALREADY_ESCALATED}, а
     * статус вне шагов конвейера — {@code NOT_APPLICABLE} без исключения: шаг мог
     * закоммититься до сбоя ответа, а параллельное действие — увести заявку дальше.
     */
    EscalationOutcome escalate(long applicationId, String step);
}
