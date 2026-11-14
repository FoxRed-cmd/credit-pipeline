package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.converter.SimpleMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * STOMP-канал (тикет 08): JWT в заголовке CONNECT, личные уведомления в
 * {@code /user/queue/notifications} и статус открытой карточки в
 * {@code /topic/applications/{id}}.
 */
class NotificationWebSocketApiTest extends ApiIntegrationTest {

    private static final String APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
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

    private final WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
    private StompSession session;

    @BeforeEach
    void setUp() {
        stompClient.setMessageConverter(new SimpleMessageConverter());
    }

    @AfterEach
    void tearDown() {
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
        stompClient.stop();
    }

    @Test
    void personalNotificationArrivesAfterStatusChange() throws Exception {
        String client = clientWithProfile();
        long applicationId = createDraft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);

        BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        session = connect(client);
        session.subscribe("/user/queue/notifications", frameHandler(frames));

        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client, "")
                        .statusCode())
                .isEqualTo(202);

        String frame = frames.poll(5, TimeUnit.SECONDS);
        assertThat(frame).isNotNull();
        assertThat((String) JsonPath.read(frame, "$.type")).isEqualTo("STATUS_CHANGED");
        assertThat(((Number) JsonPath.read(frame, "$.applicationId")).longValue())
                .isEqualTo(applicationId);
        assertThat((Object) JsonPath.read(frame, "$.id")).isNotNull();
    }

    @Test
    void openCardReceivesStatusChangeTopic() throws Exception {
        String client = clientWithProfile();
        long applicationId = createDraft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client, "")
                        .statusCode())
                .isEqualTo(202);

        BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        session = connect(client);
        session.subscribe("/topic/applications/" + applicationId, frameHandler(frames));

        runPipeline(applicationId);

        String frame = frames.poll(5, TimeUnit.SECONDS);
        assertThat(frame).isNotNull();
        assertThat((String) JsonPath.read(frame, "$.type")).isEqualTo("STATUS_CHANGED");
        assertThat(((Number) JsonPath.read(frame, "$.applicationId")).longValue())
                .isEqualTo(applicationId);
        assertThat((String) JsonPath.read(frame, "$.status")).isNotBlank();
    }

    @Test
    void connectWithoutValidTokenIsRejected() {
        assertThatThrownBy(() -> connect("not-a-jwt"))
                .hasRootCauseInstanceOf(org.springframework.messaging.simp.stomp.ConnectionLostException.class)
                .hasMessageContaining("Connection closed");
    }

    @Test
    void subscriptionToForeignApplicationIsRejected() throws Exception {
        String owner = clientWithProfile();
        long applicationId = createDraft(owner);
        String stranger = token("CLIENT");

        BlockingQueue<Throwable> errors = new LinkedBlockingQueue<>();
        session = connect(stranger, errors);
        session.subscribe("/topic/applications/" + applicationId, frameHandler(new LinkedBlockingQueue<>()));

        Throwable error = errors.poll(5, TimeUnit.SECONDS);
        assertThat(error).isNotNull();
    }

    private StompSession connect(String token) throws Exception {
        return connect(token, new LinkedBlockingQueue<>());
    }

    private StompSession connect(String token, BlockingQueue<Throwable> errors) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);
        return stompClient
                .connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new org.springframework.web.socket.WebSocketHttpHeaders(),
                        connectHeaders,
                        new StompSessionHandlerAdapter() {
                            @Override
                            public void handleTransportError(StompSession session, Throwable exception) {
                                errors.add(exception);
                            }

                            @Override
                            public void handleException(
                                    StompSession session,
                                    org.springframework.messaging.simp.stomp.StompCommand command,
                                    StompHeaders headers,
                                    byte[] payload,
                                    Throwable exception) {
                                errors.add(exception);
                            }
                        })
                .get(5, TimeUnit.SECONDS);
    }

    private static StompFrameHandler frameHandler(BlockingQueue<String> frames) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                frames.add(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        };
    }

    private String clientWithProfile() throws Exception {
        String token = token("CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        return token;
    }

    private long createDraft(String token) throws Exception {
        var response = post("/api/v1/applications", token, APPLICATION);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }
}
