package com.universalleads.modules.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "whatsapp_automation_runs")
public class WhatsAppAutomationRunEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "automation_id", nullable = false)
    private UUID automationId;

    @Column(name = "automation_name", nullable = false)
    private String automationName;

    @Column(name = "lead_id")
    private UUID leadId;

    @Column(name = "contact_id")
    private UUID contactId;

    @Column(name = "trigger_event", nullable = false)
    private String triggerEvent;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "error")
    private String error;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected WhatsAppAutomationRunEntity() {
    }

    public WhatsAppAutomationRunEntity(UUID id, UUID tenantId, UUID automationId, String automationName,
                                       UUID leadId, UUID contactId, String triggerEvent, String status,
                                       String error, Instant startedAt, Instant finishedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.automationId = automationId;
        this.automationName = automationName == null ? "" : automationName;
        this.leadId = leadId;
        this.contactId = contactId;
        this.triggerEvent = triggerEvent == null ? "" : triggerEvent;
        this.status = status == null ? "SUCCESS" : status;
        this.error = error;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getAutomationId() { return automationId; }
    public String getAutomationName() { return automationName; }
    public UUID getLeadId() { return leadId; }
    public UUID getContactId() { return contactId; }
    public String getTriggerEvent() { return triggerEvent; }
    public String getStatus() { return status; }
    public String getError() { return error; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
}
