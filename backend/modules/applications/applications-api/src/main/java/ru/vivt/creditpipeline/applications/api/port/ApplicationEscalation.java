package ru.vivt.creditpipeline.applications.api.port;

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
     * <p>Повтор после коммита идемпотентен: заявка, уже находящаяся в
     * {@code UNDER_REVIEW}, не меняется.
     */
    void escalate(long applicationId, String step);
}
