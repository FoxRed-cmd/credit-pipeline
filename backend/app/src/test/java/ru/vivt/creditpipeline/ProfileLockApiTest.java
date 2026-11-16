package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Замок профиля (ADR 0022, тикет 04): любое ручное решение специалиста фиксирует ФИО, дату
 * рождения и паспорт, автоматический отказ — нет; телефон остаётся доступным клиенту.
 */
class ProfileLockApiTest extends ApiIntegrationTest {

    /** Первый тест в JVM поднимает контекст и контейнеры; токен на 5 минут успевает истечь. */
    private static final java.time.Instant LONG_TOKEN = java.time.Instant.now().plusSeconds(3600);

    private static final String APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
            """;

    private static final String LARGE_APPLICATION = """
            { "amount": 5000000.00, "termMonths": 84, "purpose": "Покупка автомобиля" }
            """;

    private static final String BORROWER_PROFILE = """
            {
              "monthlyIncome": 85000.00,
              "incomeConfirmation": "CERTIFICATE",
              "employmentType": "PERMANENT",
              "employmentStartDate": "2021-03-01",
              "existingMonthlyPayments": 12000.00
            }
            """;

    private static final String HIGH_DEBT_PROFILE = """
            {
              "monthlyIncome": 10000.00,
              "incomeConfirmation": "DECLARED",
              "employmentType": "SELF_EMPLOYED",
              "employmentStartDate": "2024-01-01",
              "existingMonthlyPayments": 0
            }
            """;

    @Test
    void manualApprovalLocksProfileAndOnlyPhoneStaysEditable() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        String officerEmail = "locker-" + UUID.randomUUID() + "@example.com";
        String officer = token(UUID.randomUUID(), officerEmail, "OFFICER", LONG_TOKEN);

        assertThat(profileLockedAt(client)).isNull();

        assertThat(post("/api/v1/applications/" + applicationId + "/decision", officer, """
                        {
                          "decision": "APPROVED",
                          "reason": "Документы проверены, доход подтверждён",
                          "approvedAmount": 450000.00,
                          "approvedTermMonths": 36
                        }
                        """)
                        .statusCode())
                .isEqualTo(200);

        OffsetDateTime lockedAt = profileLockedAt(client);
        assertThat(lockedAt).isNotNull();
        assertThat(JsonPath.<Object>read(get("/api/v1/me", client.token()).body(), "$.clientProfile.profileLockedAt"))
                .isNotNull();

        var phoneChanged = put("/api/v1/me/profile", client.token(), profileJson("+79007654321", client.passport()));
        assertThat(phoneChanged.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(phoneChanged.body(), "$.phone")).isEqualTo("+79007654321");
        assertThat((String) JsonPath.read(phoneChanged.body(), "$.lastName")).isEqualTo("Блинов");
        assertThat(JsonPath.<Object>read(phoneChanged.body(), "$.profileLockedAt"))
                .isNotNull();

        var passportChanged =
                put("/api/v1/me/profile", client.token(), profileJson("+79007654321", newPassport(client.passport())));
        assertThat(passportChanged.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(passportChanged.body(), "$.type")).isEqualTo("/errors/profile-locked");

        var after = get("/api/v1/me", client.token());
        assertThat((String) JsonPath.read(after.body(), "$.clientProfile.passportNumber"))
                .isEqualTo(client.passport());
        assertThat((String) JsonPath.read(after.body(), "$.clientProfile.phone"))
                .isEqualTo("+79007654321");
        assertThat(profileLockedAt(client)).isEqualTo(lockedAt);

        var audit = jdbc.queryForMap(
                "select actor_id, action, details->>'decision' as decision from audit.audit_log "
                        + "where action = 'PROFILE_LOCKED' and entity_type = 'ClientProfile' and entity_id = ?",
                clientId(client.email()));
        assertThat(audit.get("action")).isEqualTo("PROFILE_LOCKED");
        assertThat(audit.get("decision")).isEqualTo("APPROVED");
        assertThat(audit.get("actor_id")).isEqualTo(officerId(officerEmail));
    }

    @Test
    void nameAndBirthDateAreRejectedOnLockedProfile() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        String officer = officerToken();
        assertThat(post("/api/v1/applications/" + applicationId + "/decision", officer, """
                        { "decision": "REJECTED", "reason": "Недостаточно подтверждённого дохода" }
                        """)
                        .statusCode())
                .isEqualTo(200);

        var renamed = put("/api/v1/me/profile", client.token(), """
                {
                  "lastName": "Фёдоров",
                  "firstName": "Кирилл",
                  "middleName": "Дмитриевич",
                  "birthDate": "1998-04-12",
                  "phone": "+79001234567",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(client.passport()));
        assertThat(renamed.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(renamed.body(), "$.type")).isEqualTo("/errors/profile-locked");

        var reborn = put("/api/v1/me/profile", client.token(), """
                {
                  "lastName": "Блинов",
                  "firstName": "Кирилл",
                  "middleName": "Дмитриевич",
                  "birthDate": "1990-01-01",
                  "phone": "+79001234567",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(client.passport()));
        assertThat(reborn.statusCode()).isEqualTo(409);

        var after = get("/api/v1/me", client.token());
        assertThat((String) JsonPath.read(after.body(), "$.clientProfile.lastName"))
                .isEqualTo("Блинов");
        assertThat((String) JsonPath.read(after.body(), "$.clientProfile.birthDate"))
                .isEqualTo("1998-04-12");
    }

    @Test
    void manualRejectionLocksProfileAndMarksDocumentsVerified() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        String officer = officerToken();

        assertThat(post("/api/v1/applications/" + applicationId + "/decision", officer, """
                        { "decision": "REJECTED", "reason": "Недостаточно подтверждённого дохода" }
                        """)
                        .statusCode())
                .isEqualTo(200);

        assertThat(profileLockedAt(client)).isNotNull();
        // Ручное решение проверяет документы независимо от исхода (ADR 0024): набор никто
        // не менял после проверки, поэтому он актуален.
        assertThat(jdbc.queryForObject(
                        "select documents_verified_at from clients.clients where id = ?",
                        OffsetDateTime.class,
                        clientId(client.email())))
                .isNotNull();
        assertThat((Boolean)
                        JsonPath.read(get("/api/v1/me", client.token()).body(), "$.clientProfile.documentsCurrent"))
                .isTrue();
    }

    @Test
    void automaticRejectionDoesNotLockProfile() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, LARGE_APPLICATION, HIGH_DEBT_PROFILE);

        var card = get("/api/v1/applications/" + applicationId, client.token());
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("REJECTED");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("rejectAutomatically");

        assertThat(profileLockedAt(client)).isNull();
        assertThat(JsonPath.<Object>read(get("/api/v1/me", client.token()).body(), "$.clientProfile.profileLockedAt"))
                .isNull();
    }

    @Test
    void repeatedManualDecisionKeepsTheFirstLock() throws Exception {
        Session client = newClient();
        long first = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        String officer = officerToken();
        assertThat(post("/api/v1/applications/" + first + "/decision", officer, """
                        { "decision": "REJECTED", "reason": "Отказ по правилам банка" }
                        """)
                        .statusCode())
                .isEqualTo(200);
        OffsetDateTime firstLock = profileLockedAt(client);
        assertThat(firstLock).isNotNull();

        // Проверка документов не мешает второй заявке снова уйти специалисту.
        jdbc.update("update clients.clients set documents_verified_at = null where id = ?", clientId(client.email()));
        long second = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + second, officer).body(), "$.status"))
                .isEqualTo("UNDER_REVIEW");
        assertThat(post("/api/v1/applications/" + second + "/decision", officer, """
                        {
                          "decision": "APPROVED",
                          "reason": "Вторая заявка одобрена",
                          "approvedAmount": 450000.00,
                          "approvedTermMonths": 36
                        }
                        """)
                        .statusCode())
                .isEqualTo(200);

        assertThat(profileLockedAt(client)).isEqualTo(firstLock);
        Integer locks = jdbc.queryForObject(
                "select count(*) from audit.audit_log where action = 'PROFILE_LOCKED' and entity_id = ?",
                Integer.class,
                clientId(client.email()));
        assertThat(locks).isEqualTo(1);
    }

    @Test
    void profileVerifiedBeforeTheLockColumnCannotChangeIdentityFields() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        assertThat(post("/api/v1/applications/" + applicationId + "/decision", officerToken(), """
                        { "decision": "REJECTED", "reason": "Документы проверены, но доход не подтверждён" }
                        """)
                        .statusCode())
                .isEqualTo(200);
        assertThat(profileLockedAt(client)).isNotNull();

        // Профиль из прошлой версии: специалист уже проверял документы, отдельной отметки
        // замка ещё нет. Проверка и должна остаться доказательством замка.
        jdbc.update("update clients.clients set profile_locked_at = null where id = ?", clientId(client.email()));

        var me = get("/api/v1/me", client.token());
        assertThat(JsonPath.<Object>read(me.body(), "$.clientProfile.profileLockedAt"))
                .isNotNull();

        var passportChanged =
                put("/api/v1/me/profile", client.token(), profileJson("+79001234567", newPassport(client.passport())));
        assertThat(passportChanged.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(passportChanged.body(), "$.type")).isEqualTo("/errors/profile-locked");

        var phoneChanged = put("/api/v1/me/profile", client.token(), profileJson("+79007654321", client.passport()));
        assertThat(phoneChanged.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(phoneChanged.body(), "$.phone")).isEqualTo("+79007654321");
    }

    private record Session(String token, String email, String passport) {}

    private String officerToken() throws Exception {
        return token(UUID.randomUUID(), "officer-" + UUID.randomUUID() + "@example.com", "OFFICER", LONG_TOKEN);
    }

    private Session newClient() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "lock-" + subject + "@example.com";
        String passport = nextPassportNumber();
        String token = token(subject, email, "CLIENT", LONG_TOKEN);
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(passport)).statusCode())
                .isEqualTo(200);
        return new Session(token, email, passport);
    }

    private long submitWithPackage(Session client, String applicationJson, String borrowerProfile) throws Exception {
        var created = post("/api/v1/applications", client.token(), applicationJson);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client.token(), borrowerProfile)
                        .statusCode())
                .isEqualTo(200);
        for (String type : List.of("PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF")) {
            assertThat(postMultipart(
                                    "/api/v1/applications/" + applicationId + "/documents",
                                    client.token(),
                                    type,
                                    type.toLowerCase() + ".pdf",
                                    "application/pdf",
                                    ("%PDF-1.7\n" + type).getBytes(StandardCharsets.UTF_8))
                            .statusCode())
                    .isEqualTo(201);
        }
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client.token(), "")
                        .statusCode())
                .isEqualTo(202);
        runPipeline(applicationId);
        return applicationId;
    }

    private static String profileJson(String phone, String passport) {
        return """
                {
                  "lastName": "Блинов",
                  "firstName": "Кирилл",
                  "middleName": "Дмитриевич",
                  "birthDate": "1998-04-12",
                  "phone": "%s",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(phone, passport);
    }

    /** Следующий номер паспорта: уникальность в схеме проверяется, а сдвиг на единицу удобно читать. */
    private static String newPassport(String passport) {
        int next = (Integer.parseInt(passport) % 999_999) + 1;
        return "%06d".formatted(next);
    }

    private OffsetDateTime profileLockedAt(Session client) {
        return jdbc.queryForObject(
                "select profile_locked_at from clients.clients where id = ?",
                OffsetDateTime.class,
                clientId(client.email()));
    }

    private long clientId(String email) {
        return jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                email);
    }

    private Long officerId(String email) {
        return jdbc.queryForObject("select id from accounts.users where email = ?", Long.class, email);
    }
}
