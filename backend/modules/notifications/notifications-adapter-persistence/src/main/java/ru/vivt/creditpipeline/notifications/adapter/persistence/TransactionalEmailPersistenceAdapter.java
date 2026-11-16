package ru.vivt.creditpipeline.notifications.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.TransactionalEmailEntity;
import ru.vivt.creditpipeline.notifications.adapter.persistence.mapper.TransactionalEmailPersistenceMapper;
import ru.vivt.creditpipeline.notifications.adapter.persistence.repository.TransactionalEmailJpaRepository;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailRepository;

/**
 * JPA-реализация outbox транзакционных писем. Методы отметок вызываются внутри транзакции
 * шедуллера: {@code FOR UPDATE SKIP LOCKED} держит строки до коммита, поэтому отметка и
 * отправка фиксируются вместе.
 */
@Component
class TransactionalEmailPersistenceAdapter implements TransactionalEmailRepository {

    private final TransactionalEmailJpaRepository emails;
    private final TransactionalEmailPersistenceMapper mapper;

    TransactionalEmailPersistenceAdapter(
            TransactionalEmailJpaRepository emails, TransactionalEmailPersistenceMapper mapper) {
        this.emails = emails;
        this.mapper = mapper;
    }

    @Override
    public TransactionalEmail save(TransactionalEmail email) {
        TransactionalEmailEntity saved = emails.saveAndFlush(mapper.toEntity(email));
        return mapper.toDomain(saved);
    }

    @Override
    public List<TransactionalEmail> lockDueBatch(OffsetDateTime now, int batchSize) {
        return emails.lockDueBatch(now, batchSize).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public void markSending(long emailId) {
        email(emailId).markSending();
    }

    @Override
    public void markSent(long emailId, OffsetDateTime sentAt) {
        email(emailId).markSent(sentAt);
    }

    @Override
    public void markFailed(long emailId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
        email(emailId).markFailed(attempts, nextAttemptAt, lastError);
    }

    @Override
    public void markDead(long emailId, int attempts, String lastError) {
        email(emailId).markDead(attempts, lastError);
    }

    private TransactionalEmailEntity email(long emailId) {
        return emails.findById(emailId)
                .orElseThrow(() -> new IllegalStateException("Письмо %d исчезло".formatted(emailId)));
    }
}
