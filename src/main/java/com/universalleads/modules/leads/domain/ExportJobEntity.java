package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "export_jobs")
public class ExportJobEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "requested_by", nullable = false)
    private UUID requestedBy;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "row_count", nullable = false)
    private int rowCount;

    @Column(name = "file_path")
    private String filePath;

    @Column(name = "error")
    private String error;

    @Column(name = "filters_json")
    private String filtersJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ExportJobEntity() {
    }

    public ExportJobEntity(UUID id, UUID tenantId, UUID requestedBy, String status, String filtersJson,
                           Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.requestedBy = requestedBy;
        this.status = status;
        this.filtersJson = filtersJson;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getRequestedBy() { return requestedBy; }
    public String getStatus() { return status; }
    public int getRowCount() { return rowCount; }
    public String getFilePath() { return filePath; }
    public String getError() { return error; }
    public String getFiltersJson() { return filtersJson; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void markRunning(Instant now) {
        this.status = "RUNNING";
        this.updatedAt = now;
    }

    public void markCompleted(String filePath, int rowCount, Instant now) {
        this.status = "COMPLETED";
        this.filePath = filePath;
        this.rowCount = rowCount;
        this.updatedAt = now;
    }

    public void markFailed(String error, Instant now) {
        this.status = "FAILED";
        this.error = error;
        this.updatedAt = now;
    }
}
