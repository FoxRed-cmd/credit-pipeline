package ru.vivt.creditpipeline.notifications.adapter.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.FrontendProperties;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.port.out.EmailSender;

/**
 * Шаблоны писем: каждый тип уведомления получает свой шаблон, «договор готов» ведёт на
 * карточку SPA с действием подписания, а presigned-ссылок в письме нет (спека 03 §3.5).
 */
class NotificationEmailRendererTest {

    private static final String FRONTEND = "http://frontend.test";

    private final NotificationEmailRenderer renderer = new NotificationEmailRenderer(new FrontendProperties(FRONTEND));

    @Test
    void contractReadyTemplateLinksToApplicationCardWithSignAction() {
        String html = renderer.render(letter(
                NotificationType.CONTRACT_READY, 42L, "Договор по заявке КЗ-1 готов", "Договор готов к подписанию."));

        assertThat(html)
                .contains("http://frontend.test/my/applications/42?action=sign")
                .contains("Договор готов к подписанию.")
                .doesNotContain("X-Amz")
                .doesNotContain("/documents/")
                .doesNotContain("presigned");
    }

    @Test
    void documentsRequestTemplateLinksToApplicationCardWithoutSignAction() {
        String html = renderer.render(
                letter(NotificationType.DOCUMENTS_REQUESTED, 42L, "Нужны документы", "Загрузите паспорт."));

        assertThat(html)
                .contains("http://frontend.test/my/applications/42")
                .doesNotContain("action=sign")
                .contains("Загрузите паспорт.");
    }

    @Test
    void statusAndDecisionTemplatesCarryNotificationText() {
        String status = renderer.render(
                letter(NotificationType.STATUS_CHANGED, 42L, "Статус заявки КЗ-1", "Заявка на рассмотрении."));
        String decision =
                renderer.render(letter(NotificationType.DECISION_MADE, 42L, "Заявка КЗ-1 одобрена", "Банк одобрил."));

        assertThat(status).contains("Статус заявки КЗ-1").contains("Заявка на рассмотрении.");
        assertThat(decision).contains("Заявка КЗ-1 одобрена").contains("Банк одобрил.");
        assertThat(status).doesNotContain("action=sign");
    }

    private static EmailSender.EmailLetter letter(
            NotificationType type, Long applicationId, String subject, String body) {
        return new EmailSender.EmailLetter("client@example.com", type, applicationId, subject, body);
    }
}
