package com.universalleads.modules.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "whatsapp_automations")
public class WhatsAppAutomationEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "trigger_type", nullable = false)
    private String triggerType;

    @Column(name = "trigger_config", nullable = false, columnDefinition = "text")
    private String triggerConfig;

    @Column(name = "conditions_json", nullable = false, columnDefinition = "text")
    private String conditionsJson;

    @Column(name = "actions_json", nullable = false, columnDefinition = "text")
    private String actionsJson;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "runs_count", nullable = false)
    private int runsCount;

    @Column(name = "last_run_at")
    private Instant lastRunAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WhatsAppAutomationEntity() {
    }

    public WhatsAppAutomationEntity(UUID id, UUID tenantId, String name, String triggerType, String triggerConfig,
                                    String conditionsJson, String actionsJson, boolean active, int runsCount,
                                    Instant lastRunAt, UUID createdBy, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.triggerType = triggerType;
        this.triggerConfig = triggerConfig == null ? "{}" : triggerConfig;
        this.conditionsJson = conditionsJson == null ? "{}" : conditionsJson;
        this.actionsJson = actionsJson == null ? "[]" : actionsJson;
        this.active = active;
        this.runsCount = runsCount;
        this.lastRunAt = lastRunAt;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String name, String triggerType, String triggerConfig, String conditionsJson,
                       String actionsJson, boolean active, Instant now) {
        this.name = name;
        this.triggerType = triggerType;
        this.triggerConfig = triggerConfig == null ? "{}" : triggerConfig;
        this.conditionsJson = conditionsJson == null ? "{}" : conditionsJson;
        this.actionsJson = actionsJson == null ? "[]" : actionsJson;
        this.active = active;
        this.updatedAt = now;
    }

    public void recordRun(Instant now) {
        this.runsCount++;
        this.lastRunAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getTriggerType() { return triggerType; }
    public String getTriggerConfig() { return triggerConfig; }
    public String getConditionsJson() { return conditionsJson; }
    public String getActionsJson() { return actionsJson; }
    public boolean isActive() { return active; }
    public int getRunsCount() { return runsCount; }
    public Instant getLastRunAt() { return lastRunAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
