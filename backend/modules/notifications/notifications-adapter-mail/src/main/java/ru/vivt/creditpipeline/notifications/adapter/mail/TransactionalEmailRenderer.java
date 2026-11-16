package ru.vivt.creditpipeline.notifications.adapter.mail;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.FrontendProperties;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;

/**
 * Рендерит транзакционные письма: свой каталог шаблонов {@code notifications/mail/transactional/}
 * и свои темы. Ссылки строятся здесь, потому что базовый адрес SPA — свойство почтового
 * адаптера; ссылка подтверждения собирается из {@code token}, присланного сценарием смены
 * почты, чтобы токен не дублировался в текстах уведомлений (ADR 0023).
 */
@Component
class TransactionalEmailRenderer {

    private static final String TEMPLATE_PREFIX = "notifications/mail/transactional/";

    private final TemplateEngine engine;
    private final String frontendBaseUrl;

    TransactionalEmailRenderer(FrontendProperties properties) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix(TEMPLATE_PREFIX);
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        this.engine = new TemplateEngine();
        this.engine.setTemplateResolver(resolver);
        this.frontendBaseUrl = properties.frontendBaseUrl();
    }

    String subject(TransactionalEmailTemplate template) {
        return switch (template) {
            case EMAIL_CHANGE_CONFIRMATION -> "Подтвердите новый адрес почты";
            case EMAIL_CHANGED_NOTICE -> "Почта изменена";
        };
    }

    String render(TransactionalEmailTemplate template, Map<String, String> parameters, String recipient) {
        Context context = new Context(Locale.forLanguageTag("ru"));
        context.setVariable("subject", subject(template));
        context.setVariable("recipient", recipient);
        context.setVariable("loginUrl", frontendBaseUrl + "/login");
        parameters.forEach(context::setVariable);
        context.setVariable("confirmUrl", confirmUrl(parameters.get("token")));
        return engine.process(file(template), context);
    }

    private String confirmUrl(String token) {
        if (token == null || token.isBlank()) {
            return frontendBaseUrl + "/login";
        }
        return frontendBaseUrl + "/email/confirm?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    private static String file(TransactionalEmailTemplate template) {
        return switch (template) {
            case EMAIL_CHANGE_CONFIRMATION -> "email-change-confirmation";
            case EMAIL_CHANGED_NOTICE -> "email-changed-notice";
        };
    }
}
