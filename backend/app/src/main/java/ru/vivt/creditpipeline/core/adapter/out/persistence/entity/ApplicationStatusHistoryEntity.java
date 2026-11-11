package ru.vivt.creditpipeline.core.adapter.out.persistence.entity;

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
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;

/** Один переход статуса заявки; создание заявки — первая строка с {@code from_status = null}. */
@Entity
@Table(name = "application_status_history")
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private UserEntity changedBy;

    @Column(name = "changed_at", nullable = false)
    private OffsetDateTime changedAt;

    protected ApplicationStatusHistoryEntity() {}

    public ApplicationStatusHistoryEntity(
            CreditApplicationEntity application,
            ApplicationStatus fromStatus,
            ApplicationStatus toStatus,
            String event,
            String comment,
            UserEntity changedBy,
            OffsetDateTime changedAt) {
        this.application = application;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.event = event;
        this.comment = comment;
        this.changedBy = changedBy;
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

    public UserEntity getChangedBy() {
        return changedBy;
    }

    public OffsetDateTime getChangedAt() {
        return changedAt;
    }
}
