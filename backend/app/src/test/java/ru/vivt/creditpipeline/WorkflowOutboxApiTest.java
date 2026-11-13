package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.repository.WorkflowCommandJpaRepository;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommand;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommandType;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.WorkflowCommands;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Команда воркфлоу пишется в outbox в транзакции отправки заявки. Релей в тестах выключен,
 * поэтому строка остаётся {@code PENDING}: это и есть сценарий «статус и команда
 * закоммичены, отправка ещё не произошла».
 */
class WorkflowOutboxApiTest extends ApiIntegrationTest {

    private static final String BORROWER_PROFILE = """
            {
              "monthlyIncome": 85000.00,
              "incomeConfirmation": "CERTIFICATE",
              "employmentType": "PERMANENT",
              "employmentStartDate": "2021-03-01",
              "existingMonthlyPayments": 12000.00
            }
            """;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WorkflowCommandJpaRepository commandRepository;

    @Autowired
    private WorkflowCommands workflowCommands;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void rolledBackStatusChangeLeavesNoWorkflowCommand() {
        long applicationId = ThreadLocalRandom.current().nextLong(1_000_000, 2_000_000);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            events.publishEvent(new ApplicationSubmittedEvent(applicationId));
            status.setRollbackOnly();
        });

        Integer commands = jdbc.queryForObject(
                "SELECT count(*) FROM pipeline.workflow_commands WHERE application_id = ?",
                Integer.class,
                applicationId);
        assertThat(commands).isZero();
    }

    @Test
    void submitCommitsPendingWorkflowCommandWithoutSendingIt() throws Exception {
        String token = token("CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        long applicationId = createDraft(token);

        assertThat(post("/api/v1/applications/" + applicationId + "/submit", token, "")
                        .statusCode())
                .isEqualTo(202);

        List<Map<String, Object>> commands = jdbc.queryForList(
                "SELECT command_type, status, attempts, sent_at, last_error "
                        + "FROM pipeline.workflow_commands WHERE application_id = ?",
                applicationId);

        assertThat(commands).hasSize(1);
        assertThat(commands.getFirst())
                .containsEntry("command_type", "SUBMITTED")
                .containsEntry("status", "PENDING")
                .containsEntry("sent_at", null)
                .containsEntry("last_error", null);
        assertThat(((Number) commands.getFirst().get("attempts")).intValue()).isZero();
    }

    @Test
    void dueBatchReturnsOnlyFirstPendingCommandOfApplication() throws Exception {
        String token = token("CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        long applicationId = createDraft(token);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", token, "")
                        .statusCode())
                .isEqualTo(202);
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status ->
                        workflowCommands.enqueue(WorkflowCommand.of(applicationId, WorkflowCommandType.SIGN)));

        List<WorkflowCommandType> due =
                commandRepository.lockDueBatch(OffsetDateTime.now().plusMinutes(1), 1000).stream()
                        .filter(command -> command.getApplicationId() == applicationId)
                        .map(command -> command.getCommandType())
                        .toList();

        assertThat(due).containsExactly(WorkflowCommandType.SUBMITTED);
    }

    @Test
    void deadEarlierCommandBlocksLaterCommandsOfTheSameApplication() {
        long applicationId = ThreadLocalRandom.current().nextLong(2_000_000, 3_000_000);
        jdbc.update(
                "INSERT INTO pipeline.workflow_commands (application_id, command_type, status, created_at) "
                        + "VALUES (?, 'SUBMITTED', 'DEAD', now())",
                applicationId);
        jdbc.update(
                "INSERT INTO pipeline.workflow_commands (application_id, command_type, created_at) "
                        + "VALUES (?, 'SIGN', now())",
                applicationId);

        List<WorkflowCommandType> due =
                commandRepository.lockDueBatch(OffsetDateTime.now().plusMinutes(1), 1000).stream()
                        .filter(command -> command.getApplicationId() == applicationId)
                        .map(command -> command.getCommandType())
                        .toList();

        assertThat(due).isEmpty();
    }

    private long createDraft(String token) throws Exception {
        var response = post("/api/v1/applications", token, """
                { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
                """);
        assertThat(response.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(response.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        return applicationId;
    }
}
