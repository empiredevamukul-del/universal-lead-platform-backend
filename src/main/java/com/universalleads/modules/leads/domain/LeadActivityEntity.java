package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "lead_activities")
public class LeadActivityEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "lead_id", nullable = false)
    private UUID leadId;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "action", nullable = false)
    private String action;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_data", columnDefinition = "jsonb")
    private Map<String, Object> beforeData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_data", columnDefinition = "jsonb")
    private Map<String, Object> afterData;

    @Column(name = "message")
    private String message;

    @Column(name = "correlation_id")
    private UUID correlationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LeadActivityEntity() {
    }

    public LeadActivityEntity(UUID id, UUID tenantId, UUID leadId, UUID actorUserId, String action,
                              Map<String, Object> beforeData, Map<String, Object> afterData,
                              UUID correlationId, Instant createdAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.leadId = leadId;
        this.actorUserId = actorUserId;
        this.action = action;
        this.beforeData = beforeData == null ? Map.of() : Map.copyOf(beforeData);
        this.afterData = afterData == null ? Map.of() : Map.copyOf(afterData);
        this.correlationId = correlationId;
        this.createdAt = createdAt;
    }

    public LeadActivityEntity(UUID id, UUID tenantId, UUID leadId, UUID actorUserId, String action,
                              Map<String, Object> beforeData, Map<String, Object> afterData,
                              String message, UUID correlationId, Instant createdAt) {
        this(id, tenantId, leadId, actorUserId, action, beforeData, afterData, correlationId, createdAt);
        this.message = message;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getLeadId() {
        return leadId;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getAction() {
        return action;
    }

    public Map<String, Object> getBeforeData() {
        return beforeData;
    }

    public Map<String, Object> getAfterData() {
        return afterData;
    }

    public String getMessage() {
        return message;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
