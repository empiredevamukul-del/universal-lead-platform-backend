package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "leads")
public class LeadEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "pipeline_id", nullable = false)
    private UUID pipelineId;

    @Column(name = "stage_id", nullable = false)
    private UUID stageId;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "phone")
    private String phone;

    @Column(name = "email")
    private String email;

    @Column(name = "budget_min")
    private BigDecimal budgetMin;

    @Column(name = "budget_max")
    private BigDecimal budgetMax;

    @Column(name = "currency", nullable = false)
    private String currency;

    @Column(name = "preferred_location")
    private String preferredLocation;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected LeadEntity() {
    }

    public LeadEntity(UUID id, UUID tenantId, UUID pipelineId, UUID stageId, UUID ownerId, String name,
                      String phone, String email, BigDecimal budgetMin, BigDecimal budgetMax, String currency,
                      String preferredLocation, String status, UUID createdBy, Instant createdAt, Instant updatedAt,
                      Instant deletedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.pipelineId = pipelineId;
        this.stageId = stageId;
        this.ownerId = ownerId;
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.currency = currency;
        this.preferredLocation = preferredLocation;
        this.status = status;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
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

    public UUID getStageId() {
        return stageId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public BigDecimal getBudgetMin() {
        return budgetMin;
    }

    public BigDecimal getBudgetMax() {
        return budgetMax;
    }

    public String getCurrency() {
        return currency;
    }

    public String getPreferredLocation() {
        return preferredLocation;
    }

    public String getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void updateDetails(String name, String phone, String email, BigDecimal budgetMin, BigDecimal budgetMax,
                              String currency, String preferredLocation, Instant now) {
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.currency = currency;
        this.preferredLocation = preferredLocation;
        this.updatedAt = now;
    }

    public void changeStage(UUID stageId, Instant now) {
        this.stageId = stageId;
        this.updatedAt = now;
    }

    public void changeOwner(UUID ownerId, Instant now) {
        this.ownerId = ownerId;
        this.updatedAt = now;
    }

    public void softDelete(Instant now) {
        this.status = "DELETED";
        this.deletedAt = now;
        this.updatedAt = now;
    }

    public Map<String, Object> snapshot() {
        Map<String, Object> values = new HashMap<>();
        values.put("id", id.toString());
        values.put("name", name);
        putIfPresent(values, "phone", phone);
        putIfPresent(values, "email", email);
        putIfPresent(values, "pipelineId", pipelineId.toString());
        putIfPresent(values, "stageId", stageId.toString());
        putIfPresent(values, "ownerId", ownerId != null ? ownerId.toString() : null);
        putIfPresent(values, "budgetMin", budgetMin != null ? budgetMin.toPlainString() : null);
        putIfPresent(values, "budgetMax", budgetMax != null ? budgetMax.toPlainString() : null);
        values.put("currency", currency.toUpperCase(Locale.ROOT));
        putIfPresent(values, "preferredLocation", preferredLocation);
        values.put("status", status);
        return values;
    }

    private static void putIfPresent(Map<String, Object> values, String key, Object value) {
        if (value != null) {
            values.put(key, value);
        }
    }
}
