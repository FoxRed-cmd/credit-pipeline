package ru.vivt.creditpipeline.accounts.adapter.keycloak;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriUtils;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.model.Roles;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/**
 * Адаптер Admin API Keycloak. Служебный токен берётся по client credentials и кешируется
 * до истечения; любая недоступность или отказ Keycloak превращается в
 * {@link KeycloakUnavailableException}, чтобы API ответил 503, а страница админки
 * показала ошибку в строке, а не упала.
 */
@Component
public class KeycloakIdentityAdmin implements IdentityAdmin {

    private static final Set<String> BUSINESS_ROLES = Set.of("CLIENT", "OFFICER", "ADMIN");
    private static final int TOKEN_SAFETY_SECONDS = 30;

    private final KeycloakAdminProperties properties;
    private final String realm;
    private final String adminBase;
    private final RestClient http;
    private final Clock clock;
    private volatile AccessToken accessToken;

    public KeycloakIdentityAdmin(KeycloakAdminProperties properties, Clock clock) {
        this.properties = properties;
        this.realm = UriUtils.encodePathSegment(properties.realm(), StandardCharsets.UTF_8);
        this.adminBase = "/admin/realms/" + realm;
        this.http = RestClient.builder()
                .baseUrl(stripTrailingSlash(properties.baseUrl()))
                .build();
        this.clock = clock;
    }

    @Override
    public IdentityUserPage findUsers(String search, int page, int size) {
        List<KeycloakUser> users = call(() -> http.get()
                .uri(uri -> {
                    UriBuilder builder = uri.path(adminBase + "/users")
                            .queryParam("first", page * size)
                            .queryParam("max", size)
                            .queryParam("briefRepresentation", false);
                    if (search != null && !search.isBlank()) {
                        builder.queryParam("search", search.trim());
                    }
                    return builder.build();
                })
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<List<KeycloakUser>>() {}));
        int total = call(() -> {
            Integer count = http.get()
                    .uri(uri -> {
                        UriBuilder builder = uri.path(adminBase + "/users/count");
                        if (search != null && !search.isBlank()) {
                            builder.queryParam("search", search.trim());
                        }
                        return builder.build();
                    })
                    .headers(headers -> headers.setBearerAuth(accessToken()))
                    .retrieve()
                    .body(Integer.class);
            return count == null ? users.size() : count;
        });
        List<IdentityUser> content = users.stream()
                .map(user -> toDomain(user, realmRolesOf(user.id())))
                .toList();
        return new IdentityUserPage(content, total);
    }

    @Override
    public Optional<IdentityUser> findById(UUID keycloakId) {
        try {
            KeycloakUser user = http.get()
                    .uri(uri -> uri.path(adminBase + "/users/{id}").build(keycloakId))
                    .headers(headers -> headers.setBearerAuth(accessToken()))
                    .retrieve()
                    .body(KeycloakUser.class);
            return Optional.ofNullable(user).map(found -> toDomain(found, realmRolesOf(found.id())));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw unavailable(exception);
        }
    }

    @Override
    public void setEnabled(UUID keycloakId, boolean enabled) {
        call(() -> http.put()
                .uri(uri -> uri.path(adminBase + "/users/{id}").build(keycloakId))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("enabled", enabled))
                .retrieve()
                .toBodilessEntity());
    }

    @Override
    public void updateNames(UUID keycloakId, String firstName, String lastName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", firstName);
        body.put("lastName", lastName);
        call(() -> http.put()
                .uri(uri -> uri.path(adminBase + "/users/{id}").build(keycloakId))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity());
    }

    @Override
    public void changeEmail(UUID keycloakId, String newEmail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", newEmail);
        body.put("username", newEmail);
        call(() -> http.put()
                .uri(uri -> uri.path(adminBase + "/users/{id}").build(keycloakId))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity());
    }

    /**
     * Keycloak фильтрует пользователей параметром {@code email} без учёта регистра; сравнение
     * в коде страхует от версий, где фильтр вернёт более широкий список.
     */
    @Override
    public boolean emailTaken(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        List<KeycloakUser> found = call(() -> http.get()
                .uri(uri -> uri.path(adminBase + "/users")
                        .queryParam("email", email.trim())
                        .queryParam("briefRepresentation", true)
                        .queryParam("max", 5)
                        .build())
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<List<KeycloakUser>>() {}));
        return found != null
                && found.stream()
                        .map(KeycloakUser::email)
                        .filter(candidate -> candidate != null)
                        .anyMatch(candidate -> candidate.equalsIgnoreCase(email.trim()));
    }

    @Override
    public void assignRole(UUID keycloakId, Role role) {
        String mappings = adminBase + "/users/{id}/role-mappings/realm";
        List<KeycloakRole> current = call(() -> http.get()
                .uri(uri -> uri.path(mappings).build(keycloakId))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<List<KeycloakRole>>() {}));
        List<KeycloakRole> toRemove = current.stream()
                .filter(existing -> BUSINESS_ROLES.contains(existing.name())
                        && !existing.name().equals(role.name()))
                .toList();
        // Сначала добавляем новую роль, потом убираем старые: при сбое между шагами
        // учётка остаётся со старой ролью, а не без роли.
        if (current.stream().noneMatch(existing -> existing.name().equals(role.name()))) {
            KeycloakRole target = call(() -> http.get()
                    .uri(uri -> uri.path(adminBase + "/roles/{name}").build(role.name()))
                    .headers(headers -> headers.setBearerAuth(accessToken()))
                    .retrieve()
                    .body(KeycloakRole.class));
            call(() -> http.post()
                    .uri(uri -> uri.path(mappings).build(keycloakId))
                    .headers(headers -> headers.setBearerAuth(accessToken()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(target))
                    .retrieve()
                    .toBodilessEntity());
        }
        if (!toRemove.isEmpty()) {
            call(() -> http.method(HttpMethod.DELETE)
                    .uri(uri -> uri.path(mappings).build(keycloakId))
                    .headers(headers -> headers.setBearerAuth(accessToken()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toRemove)
                    .retrieve()
                    .toBodilessEntity());
        }
    }

    /** GET /users не отдаёт realm-роли, поэтому роли забираются отдельным запросом на строку. */
    private List<String> realmRolesOf(String userId) {
        List<KeycloakRole> mappings = call(() -> http.get()
                .uri(uri ->
                        uri.path(adminBase + "/users/{id}/role-mappings/realm").build(userId))
                .headers(headers -> headers.setBearerAuth(accessToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<List<KeycloakRole>>() {}));
        return mappings == null
                ? List.of()
                : mappings.stream().map(KeycloakRole::name).toList();
    }

    private IdentityUser toDomain(KeycloakUser user, List<String> realmRoles) {
        return new IdentityUser(
                UUID.fromString(user.id()),
                user.username(),
                user.email(),
                user.firstName(),
                user.lastName(),
                Boolean.TRUE.equals(user.enabled()),
                Roles.highest(realmRoles).orElse(Role.CLIENT),
                createdAt(user.createdTimestamp()),
                user.serviceAccountClientId() != null);
    }

    private OffsetDateTime createdAt(Long createdTimestamp) {
        return createdTimestamp == null
                ? OffsetDateTime.now(clock)
                : OffsetDateTime.ofInstant(Instant.ofEpochMilli(createdTimestamp), ZoneOffset.UTC);
    }

    private String accessToken() {
        AccessToken cached = accessToken;
        if (cached != null && clock.instant().isBefore(cached.expiresAt())) {
            return cached.value();
        }
        synchronized (this) {
            cached = accessToken;
            if (cached != null && clock.instant().isBefore(cached.expiresAt())) {
                return cached.value();
            }
            return requestToken();
        }
    }

    private String requestToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        Map<String, Object> response = call(() -> http.post()
                .uri(uri -> uri.path("/realms/{realm}/protocol/openid-connect/token")
                        .build(realm))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {}));
        String value = response == null ? null : String.valueOf(response.get("access_token"));
        if (value == null || "null".equals(value) || value.isBlank()) {
            throw new KeycloakUnavailableException("Keycloak не выдал служебный токен", null);
        }
        long expiresIn = response.get("expires_in") instanceof Number number ? number.longValue() : 60L;
        long ttl = Math.max(expiresIn - TOKEN_SAFETY_SECONDS, 5L);
        accessToken = new AccessToken(value, clock.instant().plusSeconds(ttl));
        return value;
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException exception) {
            throw classify(exception);
        } catch (RestClientException exception) {
            throw unavailable(exception);
        }
    }

    /**
     * 4xx — это не недоступность, а ошибка настройки (нет прав, неизвестная роль): 503 здесь
     * вводил бы в заблуждение, поэтому такой ответ становится 500.
     */
    private static RuntimeException classify(RestClientResponseException exception) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new IllegalStateException(
                    "Keycloak отклонил запрос: HTTP "
                            + exception.getStatusCode().value(),
                    exception);
        }
        return unavailable(exception);
    }

    private static KeycloakUnavailableException unavailable(Exception cause) {
        return new KeycloakUnavailableException("Admin API Keycloak недоступен", cause);
    }

    private static String stripTrailingSlash(String baseUrl) {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private record AccessToken(String value, Instant expiresAt) {}

    private record KeycloakUser(
            String id,
            String username,
            String email,
            Boolean enabled,
            String firstName,
            String lastName,
            Long createdTimestamp,
            List<String> realmRoles,
            String serviceAccountClientId) {}

    private record KeycloakRole(String id, String name) {}
}
