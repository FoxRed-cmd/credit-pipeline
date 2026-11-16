package ru.vivt.creditpipeline.notifications.adapter.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.FrontendProperties;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;

/**
 * Шаблоны транзакционных писем: ссылка подтверждения ведёт на маршрут SPA
 * {@code /email/confirm?token=…}, а письмо прежнему адресу называет новый адрес.
 */
class TransactionalEmailRendererTest {

    private static final String FRONTEND = "http://frontend.test";

    private final TransactionalEmailRenderer renderer =
            new TransactionalEmailRenderer(new FrontendProperties(FRONTEND));

    @Test
    void confirmationLetterLinksToSpaConfirmRouteWithToken() {
        String token = "abc-DEF_123";

        String html = renderer.render(
                TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION,
                Map.of("token", token, "newEmail", "new@example.com"),
                "new@example.com");

        assertThat(html)
                .contains(FRONTEND + "/email/confirm?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8))
                .contains("new@example.com")
                .contains("Подтвердите новый адрес почты")
                .contains("24 часа");
    }

    @Test
    void changedNoticeTellsTheNewAddressAndLinksToLogin() {
        String html = renderer.render(
                TransactionalEmailTemplate.EMAIL_CHANGED_NOTICE,
                Map.of("newEmail", "new@example.com"),
                "old@example.com");

        assertThat(html)
                .contains("new@example.com")
                .contains("Почта изменена")
                .contains(FRONTEND + "/login")
                .doesNotContain("/email/confirm");
    }

    @Test
    void subjectsAreRussianAndDistinctPerTemplate() {
        assertThat(renderer.subject(TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION))
                .isEqualTo("Подтвердите новый адрес почты");
        assertThat(renderer.subject(TransactionalEmailTemplate.EMAIL_CHANGED_NOTICE))
                .isEqualTo("Почта изменена");
    }
}
