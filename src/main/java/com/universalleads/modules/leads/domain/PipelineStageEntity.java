package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pipeline_stages")
public class PipelineStageEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "pipeline_id", nullable = false)
    private UUID pipelineId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    @Column(name = "color")
    private String color;

    @Column(name = "stage_type", nullable = false)
    private String stageType;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PipelineStageEntity() {
    }

    public PipelineStageEntity(UUID id, UUID tenantId, UUID pipelineId, String name, int position,
                               boolean closed, String color, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.pipelineId = pipelineId;
        this.name = name;
        this.position = position;
        this.closed = closed;
        this.color = color;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.stageType = "OPEN";
    }

    public PipelineStageEntity(UUID id, UUID tenantId, UUID pipelineId, String name, int position,
                               boolean closed, String color, String stageType, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.pipelineId = pipelineId;
        this.name = name;
        this.position = position;
        this.closed = closed;
        this.color = color;
        this.stageType = stageType == null || stageType.isBlank() ? "OPEN" : stageType.toUpperCase(java.util.Locale.ROOT);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getPipelineId() {
        return pipelineId;
    }

    public String getName() {
        return name;
    }

    public int getPosition() {
        return position;
    }

    public boolean isClosed() {
        return closed;
    }

    public String getColor() {
        return color;
    }

    public String getStageType() {
        return stageType == null || stageType.isBlank() ? "OPEN" : stageType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void update(String name, int position, boolean closed, String color, Instant now) {
        update(name, position, closed, color, this.stageType, now);
    }

    public void update(String name, int position, boolean closed, String color, String stageType, Instant now) {
        this.name = name;
        this.position = position;
        this.closed = closed;
        this.color = color;
        if (stageType != null && !stageType.isBlank()) {
            this.stageType = stageType.toUpperCase(java.util.Locale.ROOT);
        }
        this.updatedAt = now;
    }
}
