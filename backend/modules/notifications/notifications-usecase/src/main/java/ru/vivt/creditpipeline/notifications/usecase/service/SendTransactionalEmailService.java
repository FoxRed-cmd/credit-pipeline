package ru.vivt.creditpipeline.notifications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;
import ru.vivt.creditpipeline.notifications.usecase.command.SendTransactionalEmailCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.SendTransactionalEmail;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailRepository;

/**
 * Пишет задание транзакционного письма в транзакции вызывающего сценария (ADR 0011): откат
 * бизнес-операции не оставляет письма, а недоступность почты не откатывает операцию и не
 * заставляет пользователя ждать SMTP. В таблице {@code notifications.notifications} строки
 * не появляются — это не «Уведомление» (ADR 0023).
 */
@Service
@Transactional(propagation = Propagation.REQUIRED)
public class SendTransactionalEmailService implements SendTransactionalEmail {

    private final TransactionalEmailRepository emails;
    private final Clock clock;

    public SendTransactionalEmailService(TransactionalEmailRepository emails, Clock clock) {
        this.emails = emails;
        this.clock = clock;
    }

    @Override
    public void send(SendTransactionalEmailCommand command) {
        emails.save(TransactionalEmail.pending(
                command.recipient(), command.template(), command.parameters(), OffsetDateTime.now(clock)));
    }
}
