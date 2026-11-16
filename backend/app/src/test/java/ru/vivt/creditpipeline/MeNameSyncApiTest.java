package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.vivt.creditpipeline.accounts.api.port.IdentityNameSync;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * ADR 0021: {@code /me} догоняет Keycloak именем профиля, когда claims ещё старые, и не
 * трогает учётную запись, если имя совпадает или профиля ещё нет.
 */
class MeNameSyncApiTest extends ApiIntegrationTest {

    @MockitoBean
    private IdentityNameSync identityNames;

    @Test
    void meSendsProfileNameToKeycloakWhileTokenStillHasTheOldOne() throws Exception {
        UUID subject = UUID.randomUUID();
        String token = tokenWithName(subject, email(subject), "CLIENT", "Мария", "Петрова");
        assertThat(put("/api/v1/me/profile", token, profileJson("Иванов", "Иван"))
                        .statusCode())
                .isEqualTo(200);
        reset(identityNames);

        var me = get("/api/v1/me", token);

        assertThat(me.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(me.body(), "$.clientProfile.lastName"))
                .isEqualTo("Иванов");
        assertThat((String) JsonPath.read(me.body(), "$.clientProfile.firstName"))
                .isEqualTo("Иван");
        verify(identityNames).sync(subject, "Иван", "Иванов");
    }

    @Test
    void meDoesNotTouchKeycloakWhenClaimsMatchTheProfile() throws Exception {
        UUID subject = UUID.randomUUID();
        String token = tokenWithName(subject, email(subject), "CLIENT", "Иван", "Иванов");
        assertThat(put("/api/v1/me/profile", token, profileJson("Иванов", "Иван"))
                        .statusCode())
                .isEqualTo(200);
        reset(identityNames);

        assertThat(get("/api/v1/me", token).statusCode()).isEqualTo(200);

        verify(identityNames, never()).sync(any(), any(), any());
    }

    @Test
    void meWithoutProfileDoesNotTouchKeycloak() throws Exception {
        UUID subject = UUID.randomUUID();
        String token = tokenWithName(subject, email(subject), "CLIENT", "Мария", "Петрова");

        assertThat(get("/api/v1/me", token).statusCode()).isEqualTo(200);

        verify(identityNames, never()).sync(any(), any(), any());
    }

    @Test
    void officerMeDoesNotTouchKeycloakEvenWhenClaimsDifferFromEmployeeRow() throws Exception {
        UUID subject = UUID.randomUUID();
        String token = tokenWithName(subject, email(subject), "OFFICER", "Мария", "Петрова");

        assertThat(get("/api/v1/me", token).statusCode()).isEqualTo(200);

        verify(identityNames, never()).sync(any(), any(), any());
    }

    private static String email(UUID subject) {
        return "client-" + subject + "@example.com";
    }

    private static String profileJson(String lastName, String firstName) {
        return """
                {
                  "lastName": "%s",
                  "firstName": "%s",
                  "birthDate": "1998-04-12",
                  "phone": "+79001234567",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(lastName, firstName, nextPassportNumber());
    }
}
