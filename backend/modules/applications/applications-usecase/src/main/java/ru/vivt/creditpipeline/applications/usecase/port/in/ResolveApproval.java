package ru.vivt.creditpipeline.applications.usecase.port.in;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;

/**
 * Разрешение одобренного предложения по запросу воркфлоу: подпись, отказ или истечение
 * срока. Метод идемпотентен: повтор после коммита возвращает текущее состояние, а выдача
 * после подписи не создаёт второй переход.
 */
public interface ResolveApproval {

    /** Срок действия одобрения; {@code null}, если заявка уже не в {@code APPROVED}. */
    OffsetDateTime approvalDeadline(long applicationId);

    ApprovalState resolve(long applicationId);
}
