package ru.vivt.creditpipeline.clients.api.port;

import java.time.OffsetDateTime;

/**
 * Отметка проверки пакета документов клиента. Её ставит специалист при первом ручном
 * одобрении: с этого момента пакет считается актуальным, а следующая заявка клиента
 * может пройти автоматически (спека 01 §3.2).
 */
public interface ClientDocumentVerification {

    void markVerified(long clientId, OffsetDateTime verifiedAt);
}
