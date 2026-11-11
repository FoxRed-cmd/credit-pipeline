package ru.vivt.creditpipeline.config;

import java.net.URL;
import java.util.Objects;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Проверяет, что токен выписан ожидаемым issuer.
 *
 * <p>Нужен, потому что backend получает JWKS по внутреннему адресу контейнера
 * ({@code http://keycloak:8080/...}), а в токене issuer — внешний
 * ({@code http://localhost:8081/...}). Сравнивать эти адреса напрямую нельзя.
 */
public final class JwtIssuerValidator implements OAuth2TokenValidator<Jwt> {

    private static final String INVALID_TOKEN = "invalid_token";

    private final String expectedIssuer;

    public JwtIssuerValidator(String expectedIssuer) {
        this.expectedIssuer = Objects.requireNonNull(expectedIssuer, "expectedIssuer");
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        URL issuer = token.getIssuer();
        if (issuer != null && expectedIssuer.equals(issuer.toString())) {
            return OAuth2TokenValidatorResult.success();
        }
        OAuth2Error error = new OAuth2Error(INVALID_TOKEN, "Неверный issuer токена: ожидался " + expectedIssuer, null);
        return OAuth2TokenValidatorResult.failure(error);
    }
}
