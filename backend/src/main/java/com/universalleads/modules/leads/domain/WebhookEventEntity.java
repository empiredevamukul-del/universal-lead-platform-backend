package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webhook_events")
public class WebhookEventEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "external_ref")
    private String externalRef;

    @Column(name = "raw_payload", nullable = false)
    private String rawPayload;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "lead_id")
    private UUID leadId;

    @Column(name = "error")
    private String error;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WebhookEventEntity() {
    }

    public WebhookEventEntity(UUID id, UUID tenantId, String provider, String externalRef, String rawPayload,
                              String status, UUID leadId, String error, Instant createdAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.provider = provider;
        this.externalRef = externalRef;
        this.rawPayload = rawPayload == null ? "{}" : rawPayload;
        this.status = status;
        this.leadId = leadId;
        this.error = error;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getProvider() { return provider; }
    public String getExternalRef() { return externalRef; }
    public String getRawPayload() { return rawPayload; }
    public String getStatus() { return status; }
    public UUID getLeadId() { return leadId; }
    public String getError() { return error; }
    public Instant getCreatedAt() { return createdAt; }

    public void resolve(String status, UUID leadId, String error) {
        this.status = status;
        this.leadId = leadId;
        this.error = error;
    }
}
