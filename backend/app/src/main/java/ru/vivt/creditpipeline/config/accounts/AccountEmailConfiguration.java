package ru.vivt.creditpipeline.config.accounts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.vivt.creditpipeline.accounts.domain.service.EmailChangeTokenHasher;

/**
 * Composition root смены почты: серверный секрет для хеша токена из письма. В базе лежит
 * только HMAC, поэтому дамп не даёт действующей ссылки (ADR 0023).
 */
@Configuration(proxyBeanMethods = false)
public class AccountEmailConfiguration {

    @Bean
    EmailChangeTokenHasher emailChangeTokenHasher(@Value("${app.email-change.secret}") String secret) {
        return new EmailChangeTokenHasher(secret);
    }
}
