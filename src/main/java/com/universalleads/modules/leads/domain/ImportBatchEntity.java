package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "import_batches")
public class ImportBatchEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "uploaded_by", nullable = false)
    private UUID uploadedBy;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "valid_rows", nullable = false)
    private int validRows;

    @Column(name = "error_rows", nullable = false)
    private int errorRows;

    @Column(name = "duplicate_rows", nullable = false)
    private int duplicateRows;

    @Column(name = "imported_rows", nullable = false)
    private int importedRows;

    @Column(name = "updated_rows", nullable = false)
    private int updatedRows;

    @Column(name = "skipped_rows", nullable = false)
    private int skippedRows;

    @Column(name = "failed_rows", nullable = false)
    private int failedRows;

    @Column(name = "assign_mode")
    private String assignMode;

    @Column(name = "payload_json", nullable = false)
    private String payloadJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ImportBatchEntity() {
    }

    public ImportBatchEntity(UUID id, UUID tenantId, String fileName, UUID uploadedBy, String status,
                             int totalRows, int validRows, int errorRows, int duplicateRows,
                             String payloadJson, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.fileName = fileName;
        this.uploadedBy = uploadedBy;
        this.status = status;
        this.totalRows = totalRows;
        this.validRows = validRows;
        this.errorRows = errorRows;
        this.duplicateRows = duplicateRows;
        this.payloadJson = payloadJson == null ? "[]" : payloadJson;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getFileName() { return fileName; }
    public UUID getUploadedBy() { return uploadedBy; }
    public String getStatus() { return status; }
    public int getTotalRows() { return totalRows; }
    public int getValidRows() { return validRows; }
    public int getErrorRows() { return errorRows; }
    public int getDuplicateRows() { return duplicateRows; }
    public int getImportedRows() { return importedRows; }
    public int getUpdatedRows() { return updatedRows; }
    public int getSkippedRows() { return skippedRows; }
    public int getFailedRows() { return failedRows; }
    public String getAssignMode() { return assignMode; }
    public String getPayloadJson() { return payloadJson; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setAssignSettings(String assignModeJson, Instant now) {
        this.assignMode = assignModeJson;
        this.updatedAt = now;
    }

    public void complete(String assignMode, int imported, int updated, int skipped, int failed, Instant now) {
        this.status = "COMPLETED";
        this.assignMode = assignMode;
        this.importedRows = imported;
        this.updatedRows = updated;
        this.skippedRows = skipped;
        this.failedRows = failed;
        this.updatedAt = now;
    }
}
