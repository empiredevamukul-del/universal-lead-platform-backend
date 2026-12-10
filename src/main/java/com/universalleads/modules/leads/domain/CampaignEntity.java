package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "campaigns")
public class CampaignEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "external_id")
    private String externalId;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CampaignEntity() {
    }

    public CampaignEntity(UUID id, UUID tenantId, UUID sourceId, String name, String externalId, boolean active,
                          Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.sourceId = sourceId;
        this.name = name;
        this.externalId = externalId;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getSourceId() { return sourceId; }
    public String getName() { return name; }
    public String getExternalId() { return externalId; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
