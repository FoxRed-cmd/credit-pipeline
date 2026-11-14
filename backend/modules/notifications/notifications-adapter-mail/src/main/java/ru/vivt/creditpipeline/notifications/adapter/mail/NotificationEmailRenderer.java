package ru.vivt.creditpipeline.notifications.adapter.mail;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.port.out.EmailSender;

/**
 * Рендерит HTML-письмо по типу уведомления: четыре шаблона для смены статуса, запроса
 * документов, решения и готового договора. Текст уведомления — источник правды, шаблон
 * добавляет оформление и ссылку на карточку заявки.
 */
@Component
class NotificationEmailRenderer {

    private static final String TEMPLATE_PREFIX = "notifications/mail/";

    private final TemplateEngine engine;
    private final String frontendBaseUrl;

    NotificationEmailRenderer(@Value("${app.frontend-base-url:http://localhost:5173}") String frontendBaseUrl) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix(TEMPLATE_PREFIX);
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        this.engine = new TemplateEngine();
        this.engine.setTemplateResolver(resolver);
        this.frontendBaseUrl = frontendBaseUrl;
    }

    String render(EmailSender.EmailLetter letter) {
        Context context = new Context(Locale.forLanguageTag("ru"));
        context.setVariable("subject", letter.subject());
        context.setVariable("body", letter.body());
        context.setVariable("applicationUrl", applicationCardUrl(letter.applicationId()));
        context.setVariable("signUrl", signUrl(letter.applicationId()));
        return engine.process(template(letter.type()), context);
    }

    private String applicationCardUrl(Long applicationId) {
        return applicationId == null
                ? frontendBaseUrl + "/my/applications"
                : frontendBaseUrl + "/my/applications/" + applicationId;
    }

    /** Ссылка на карточку SPA, а не на presigned-URL документа: его срок жизни — 5 минут. */
    private String signUrl(Long applicationId) {
        return applicationCardUrl(applicationId) + "?action=sign";
    }

    private static String template(NotificationType type) {
        return switch (type) {
            case STATUS_CHANGED -> "status-changed";
            case DOCUMENTS_REQUESTED -> "documents-requested";
            case DECISION_MADE -> "decision-made";
            case CONTRACT_READY -> "contract-ready";
        };
    }
}
