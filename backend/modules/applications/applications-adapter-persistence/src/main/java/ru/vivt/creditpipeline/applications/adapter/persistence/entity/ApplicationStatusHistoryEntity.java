package ru.vivt.creditpipeline.applications.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

/**
 * Один переход статуса заявки; создание заявки — первая строка с {@code from_status = null}.
 * Автор перехода хранится снимком id и email, без связи с соседней схемой accounts.
 */
@Entity
@Table(schema = "applications", name = "application_status_history")
public class ApplicationStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private CreditApplicationEntity application;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 24)
    private ApplicationStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 24)
    private ApplicationStatus toStatus;

    @Column(nullable = false, length = 32)
    private String event;

    @Column(columnDefinition = "text")
    private String comment;

    @Column(name = "changed_by_user_id")
    private Long changedByUserId;

    @Column(name = "changed_by_email", length = 255)
    private String changedByEmail;

    @Column(name = "changed_at", nullable = false)
    private OffsetDateTime changedAt;

    protected ApplicationStatusHistoryEntity() {}

    public ApplicationStatusHistoryEntity(
            CreditApplicationEntity application,
            ApplicationStatus fromStatus,
            ApplicationStatus toStatus,
            String event,
            String comment,
            Long changedByUserId,
            String changedByEmail,
            OffsetDateTime changedAt) {
        this.application = application;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.event = event;
        this.comment = comment;
        this.changedByUserId = changedByUserId;
        this.changedByEmail = changedByEmail;
        this.changedAt = changedAt;
    }

    public Long getId() {
        return id;
    }

    public CreditApplicationEntity getApplication() {
        return application;
    }

    public ApplicationStatus getFromStatus() {
        return fromStatus;
    }

    public ApplicationStatus getToStatus() {
        return toStatus;
    }

    public String getEvent() {
        return event;
    }

    public String getComment() {
        return comment;
    }

    public Long getChangedByUserId() {
        return changedByUserId;
    }

    public String getChangedByEmail() {
        return changedByEmail;
    }

    public OffsetDateTime getChangedAt() {
        return changedAt;
    }
}
