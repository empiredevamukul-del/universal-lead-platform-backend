package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lead_integrations")
public class LeadIntegrationEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "secret_hash")
    private String secretHash;

    @Column(name = "last_received_at")
    private Instant lastReceivedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LeadIntegrationEntity() {
    }

    public LeadIntegrationEntity(UUID id, UUID tenantId, String provider, UUID sourceId, String secretHash,
                                 Instant lastReceivedAt, UUID createdBy, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.provider = provider;
        this.sourceId = sourceId;
        this.secretHash = secretHash;
        this.lastReceivedAt = lastReceivedAt;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getProvider() { return provider; }
    public UUID getSourceId() { return sourceId; }
    public String getSecretHash() { return secretHash; }
    public Instant getLastReceivedAt() { return lastReceivedAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void rotateSecret(String secretHash, UUID sourceId, UUID actorId, Instant now) {
        this.secretHash = secretHash;
        this.sourceId = sourceId;
        this.createdBy = actorId;
        this.updatedAt = now;
    }

    public void touchReceived(Instant now) {
        this.lastReceivedAt = now;
        this.updatedAt = now;
    }
}
