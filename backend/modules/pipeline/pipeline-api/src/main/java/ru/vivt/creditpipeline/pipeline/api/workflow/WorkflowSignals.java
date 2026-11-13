package ru.vivt.creditpipeline.pipeline.api.workflow;

/**
 * Имена сигналов воркфлоу. Строки — часть внешнего контракта Temporal: переименование
 * ломает уже запущенные экземпляры, поэтому они собраны в одном месте.
 */
public final class WorkflowSignals {

    /** Заявка отправлена: первая отправка стартует процесс, повторная будит ожидание документов. */
    public static final String DOCUMENTS_UPLOADED = "documentsUploaded";

    /** Клиент подписал договор: ожидание одобрения завершается досрочно. */
    public static final String SIGN = "sign";

    /** Клиент отказался от предложения. */
    public static final String DECLINE = "decline";

    /** Специалист вынес решение по заявке из очереди исключений. */
    public static final String OFFICER_DECISION = "officerDecision";

    /** Аварийная выдача после подписания. */
    public static final String ISSUE_MANUALLY = "issueManually";

    private WorkflowSignals() {}
}
