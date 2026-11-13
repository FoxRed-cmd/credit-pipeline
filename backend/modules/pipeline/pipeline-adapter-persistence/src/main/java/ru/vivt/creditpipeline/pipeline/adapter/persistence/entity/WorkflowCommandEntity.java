package ru.vivt.creditpipeline.pipeline.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommandType;

/**
 * Строка outbox {@code pipeline.workflow_commands}. {@code application_id} ссылается на
 * схему applications по значению, без FK между схемами.
 */
@Entity
@Table(schema = "pipeline", name = "workflow_commands")
public class WorkflowCommandEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "command_type", nullable = false, length = 24)
    private WorkflowCommandType commandType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private WorkflowCommandStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private OffsetDateTime nextAttemptAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    protected WorkflowCommandEntity() {}

    public WorkflowCommandEntity(
            long applicationId,
            WorkflowCommandType commandType,
            Map<String, Object> payload,
            WorkflowCommandStatus status,
            int attempts,
            OffsetDateTime nextAttemptAt,
            OffsetDateTime createdAt) {
        this.applicationId = applicationId;
        this.commandType = commandType;
        this.payload = payload;
        this.status = status;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.createdAt = createdAt;
    }

    public void markSent(OffsetDateTime sentAt) {
        this.status = WorkflowCommandStatus.SENT;
        this.sentAt = sentAt;
        this.lastError = null;
    }

    public void reschedule(int attempts, OffsetDateTime nextAttemptAt, String lastError) {
        this.status = WorkflowCommandStatus.PENDING;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.lastError = lastError;
    }

    public void markDead(int attempts, String lastError) {
        this.status = WorkflowCommandStatus.DEAD;
        this.attempts = attempts;
        this.lastError = lastError;
    }

    public Long getId() {
        return id;
    }

    public long getApplicationId() {
        return applicationId;
    }

    public WorkflowCommandType getCommandType() {
        return commandType;
    }

    public int getAttempts() {
        return attempts;
    }
}
