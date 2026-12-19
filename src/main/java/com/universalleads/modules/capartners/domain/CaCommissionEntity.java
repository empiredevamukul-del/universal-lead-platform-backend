package com.universalleads.modules.capartners.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "ca_commissions")
public class CaCommissionEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "partner_id", nullable = false)
    private UUID partnerId;

    @Column(name = "lead_id")
    private UUID leadId;

    @Column(name = "client_name", nullable = false)
    private String clientName;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "remark")
    private String remark;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CaCommissionEntity() {
    }

    public CaCommissionEntity(UUID id, UUID tenantId, UUID partnerId, UUID leadId, String clientName,
                              LocalDate entryDate, BigDecimal amount, String status, String remark,
                              Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.partnerId = partnerId;
        this.leadId = leadId;
        this.clientName = clientName;
        this.entryDate = entryDate;
        this.amount = amount == null ? BigDecimal.ZERO : amount;
        this.status = status == null ? "PENDING" : status;
        this.remark = remark;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(UUID leadId, String clientName, LocalDate entryDate, BigDecimal amount, String status,
                       String remark, Instant now) {
        this.leadId = leadId;
        this.clientName = clientName;
        this.entryDate = entryDate;
        this.amount = amount == null ? BigDecimal.ZERO : amount;
        this.status = status;
        this.remark = remark;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getPartnerId() { return partnerId; }
    public UUID getLeadId() { return leadId; }
    public String getClientName() { return clientName; }
    public LocalDate getEntryDate() { return entryDate; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getRemark() { return remark; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
