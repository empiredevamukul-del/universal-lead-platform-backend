package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    @Column(name = "company")
    private String company;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "campaign_id")
    private UUID campaignId;

    @Column(name = "external_ref")
    private String externalRef;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "form_answers", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> formAnswers;

    @Column(name = "priority", nullable = false)
    private String priority;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "assignment_rule_id")
    private UUID assignmentRuleId;

    @Column(name = "next_followup_at")
    private Instant nextFollowupAt;

    @Column(name = "follow_up_note")
    private String followUpNote;

    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    @Column(name = "converted_at")
    private Instant convertedAt;

    @Column(name = "lost_reason")
    private String lostReason;

    @Column(name = "duplicate_of_id")
    private UUID duplicateOfId;

    @Column(name = "import_batch_id")
    private UUID importBatchId;

    @Column(name = "site")
    private String site;

    @Column(name = "referred_by_partner_id")
    private UUID referredByPartnerId;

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
        this.formAnswers = new HashMap<>();
        this.priority = "MEDIUM";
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

    public String getCompany() { return company; }
    public UUID getSourceId() { return sourceId; }
    public UUID getCampaignId() { return campaignId; }
    public String getExternalRef() { return externalRef; }
    public Map<String, Object> getFormAnswers() { return formAnswers == null ? Map.of() : formAnswers; }
    public String getPriority() { return priority == null ? "MEDIUM" : priority; }
    public Instant getAssignedAt() { return assignedAt; }
    public UUID getAssignmentRuleId() { return assignmentRuleId; }
    public Instant getNextFollowupAt() { return nextFollowupAt; }
    public String getFollowUpNote() { return followUpNote; }
    public Instant getLastActivityAt() { return lastActivityAt; }
    public Instant getConvertedAt() { return convertedAt; }
    public String getLostReason() { return lostReason; }
    public UUID getDuplicateOfId() { return duplicateOfId; }
    public UUID getImportBatchId() { return importBatchId; }
    public String getSite() { return site; }
    public UUID getReferredByPartnerId() { return referredByPartnerId; }
    public void setReferredByPartnerId(UUID referredByPartnerId) { this.referredByPartnerId = referredByPartnerId; }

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
        this.lastActivityAt = now;
    }

    public void applyStageOutcome(String stageType, String lostReason, Instant now) {
        if ("CONVERTED".equals(stageType)) {
            this.convertedAt = now;
            this.lostReason = null;
        } else if ("LOST".equals(stageType)) {
            this.lostReason = lostReason;
            this.convertedAt = null;
        } else {
            this.convertedAt = null;
            this.lostReason = null;
        }
    }

    public void changeOwner(UUID ownerId, Instant now) {
        this.ownerId = ownerId;
        this.assignmentRuleId = null;
        this.assignedAt = ownerId == null ? null : now;
        this.updatedAt = now;
    }

    public void assignByRule(UUID ownerId, UUID ruleId, Instant now) {
        this.ownerId = ownerId;
        this.assignmentRuleId = ruleId;
        this.assignedAt = now;
        this.updatedAt = now;
    }

    public void updateBranding(String company, UUID sourceId, UUID campaignId, String priority,
                               String site, Instant nextFollowupAt, Instant now) {
        this.company = company;
        this.sourceId = sourceId;
        this.campaignId = campaignId;
        if (priority != null && !priority.isBlank()) {
            this.priority = priority.toUpperCase(Locale.ROOT);
        }
        this.site = site;
        if (nextFollowupAt != null) {
            this.nextFollowupAt = nextFollowupAt;
        }
        this.updatedAt = now;
    }

    public void setImportContext(UUID importBatchId, String externalRef, Map<String, Object> answers) {
        this.importBatchId = importBatchId;
        if (externalRef != null && !externalRef.isBlank()) {
            this.externalRef = externalRef;
        }
        if (answers != null && !answers.isEmpty()) {
            this.formAnswers = new HashMap<>(answers);
        }
    }

    public void scheduleFollowup(Instant followUpAt, String note, Instant now) {
        this.nextFollowupAt = followUpAt;
        this.followUpNote = note;
        this.lastActivityAt = now;
        this.updatedAt = now;
    }

    public void clearNextFollowup(Instant now) {
        this.nextFollowupAt = null;
        this.followUpNote = null;
        this.lastActivityAt = now;
        this.updatedAt = now;
    }

    public void touchActivity(Instant now) {
        this.lastActivityAt = now;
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
        putIfPresent(values, "company", company);
        putIfPresent(values, "sourceId", sourceId != null ? sourceId.toString() : null);
        putIfPresent(values, "campaignId", campaignId != null ? campaignId.toString() : null);
        putIfPresent(values, "externalRef", externalRef);
        values.put("priority", getPriority());
        putIfPresent(values, "nextFollowupAt", nextFollowupAt != null ? nextFollowupAt.toString() : null);
        putIfPresent(values, "lostReason", lostReason);
        putIfPresent(values, "site", site);
        values.put("status", status);
        return values;
    }

    private static void putIfPresent(Map<String, Object> values, String key, Object value) {
        if (value != null) {
            values.put(key, value);
        }
    }
}
