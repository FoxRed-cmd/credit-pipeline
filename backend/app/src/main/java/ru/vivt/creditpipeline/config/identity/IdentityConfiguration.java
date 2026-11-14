package ru.vivt.creditpipeline.config.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.vivt.creditpipeline.identity.domain.service.IdentityCodeHasher;

/** Composition root модуля подтверждения личности: серверный секрет для HMAC. */
@Configuration(proxyBeanMethods = false)
public class IdentityConfiguration {

    @Bean
    IdentityCodeHasher identityCodeHasher(@Value("${app.identity-verification.secret}") String secret) {
        return new IdentityCodeHasher(secret);
    }
}
