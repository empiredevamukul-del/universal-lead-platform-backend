package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assignment_rules")
public class AssignmentRuleEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "priority", nullable = false)
    private int priority;

    @Column(name = "is_default", nullable = false)
    private boolean defaultRule;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "campaign_id")
    private UUID campaignId;

    @Column(name = "require_checked_in", nullable = false)
    private boolean requireCheckedIn;

    @Column(name = "within_working_hours", nullable = false)
    private boolean withinWorkingHours;

    @Column(name = "max_untouched")
    private Integer maxUntouched;

    @Column(name = "skip_on_leave", nullable = false)
    private boolean skipOnLeave;

    @Column(name = "fallback_mode", nullable = false)
    private String fallbackMode;

    @Column(name = "fallback_user_id")
    private UUID fallbackUserId;

    @Column(name = "last_user_id")
    private UUID lastUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AssignmentRuleEntity() {
    }

    public AssignmentRuleEntity(UUID id, UUID tenantId, String name, int priority, boolean defaultRule,
                                boolean active, UUID sourceId, UUID campaignId, boolean requireCheckedIn,
                                boolean withinWorkingHours, Integer maxUntouched, boolean skipOnLeave,
                                String fallbackMode, UUID fallbackUserId, UUID lastUserId,
                                Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.priority = priority;
        this.defaultRule = defaultRule;
        this.active = active;
        this.sourceId = sourceId;
        this.campaignId = campaignId;
        this.requireCheckedIn = requireCheckedIn;
        this.withinWorkingHours = withinWorkingHours;
        this.maxUntouched = maxUntouched;
        this.skipOnLeave = skipOnLeave;
        this.fallbackMode = fallbackMode == null ? "UNASSIGNED" : fallbackMode;
        this.fallbackUserId = fallbackUserId;
        this.lastUserId = lastUserId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public int getPriority() { return priority; }
    public boolean isDefaultRule() { return defaultRule; }
    public boolean isActive() { return active; }
    public UUID getSourceId() { return sourceId; }
    public UUID getCampaignId() { return campaignId; }
    public boolean isRequireCheckedIn() { return requireCheckedIn; }
    public boolean isWithinWorkingHours() { return withinWorkingHours; }
    public Integer getMaxUntouched() { return maxUntouched; }
    public boolean isSkipOnLeave() { return skipOnLeave; }
    public String getFallbackMode() { return fallbackMode; }
    public UUID getFallbackUserId() { return fallbackUserId; }
    public UUID getLastUserId() { return lastUserId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(String name, int priority, boolean defaultRule, boolean active, UUID sourceId,
                       UUID campaignId, boolean requireCheckedIn, boolean withinWorkingHours,
                       Integer maxUntouched, boolean skipOnLeave, String fallbackMode,
                       UUID fallbackUserId, Instant now) {
        this.name = name;
        this.priority = priority;
        this.defaultRule = defaultRule;
        this.active = active;
        this.sourceId = sourceId;
        this.campaignId = campaignId;
        this.requireCheckedIn = requireCheckedIn;
        this.withinWorkingHours = withinWorkingHours;
        this.maxUntouched = maxUntouched;
        this.skipOnLeave = skipOnLeave;
        this.fallbackMode = fallbackMode == null ? "UNASSIGNED" : fallbackMode;
        this.fallbackUserId = fallbackUserId;
        this.updatedAt = now;
    }

    public void setPriority(int priority, Instant now) {
        this.priority = priority;
        this.updatedAt = now;
    }

    public void setLastUserId(UUID lastUserId, Instant now) {
        this.lastUserId = lastUserId;
        this.updatedAt = now;
    }
}
