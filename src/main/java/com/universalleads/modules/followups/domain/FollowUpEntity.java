package com.universalleads.modules.followups.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "follow_ups")
public class FollowUpEntity {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_CANCELLED = "CANCELLED";

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "lead_id", nullable = false)
    private UUID leadId;

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "type", nullable = false)
    private String type;

    @Column(name = "assigned_user_id")
    private UUID assignedUserId;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "note")
    private String note;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FollowUpEntity() {
    }

    public FollowUpEntity(UUID id, UUID tenantId, UUID leadId, String subject, String type,
                          UUID assignedUserId, Instant scheduledAt, String status, String note,
                          UUID createdBy, Instant completedAt, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.leadId = leadId;
        this.subject = subject == null ? "" : subject;
        this.type = type == null || type.isBlank() ? "Call" : type;
        this.assignedUserId = assignedUserId;
        this.scheduledAt = scheduledAt;
        this.status = status == null ? STATUS_PENDING : status;
        this.note = note;
        this.createdBy = createdBy;
        this.completedAt = completedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void complete(Instant now) {
        this.status = STATUS_DONE;
        this.completedAt = now;
        this.updatedAt = now;
    }

    public void reschedule(Instant newAt, Instant now) {
        this.scheduledAt = newAt;
        if (STATUS_DONE.equals(this.status)) {
            this.status = STATUS_PENDING;
            this.completedAt = null;
        }
        this.updatedAt = now;
    }

    public void updateDetails(String subject, String type, String note, Instant now) {
        this.subject = subject;
        this.type = type;
        this.note = note;
        this.updatedAt = now;
    }

    public void reassign(UUID userId, Instant now) {
        this.assignedUserId = userId;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getLeadId() { return leadId; }
    public String getSubject() { return subject; }
    public String getType() { return type; }
    public UUID getAssignedUserId() { return assignedUserId; }
    public Instant getScheduledAt() { return scheduledAt; }
    public String getStatus() { return status; }
    public String getNote() { return note; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
