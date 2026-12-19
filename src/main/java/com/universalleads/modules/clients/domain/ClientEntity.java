package com.universalleads.modules.clients.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "clients")
public class ClientEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "lead_id")
    private UUID leadId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "company")
    private String company;

    @Column(name = "service")
    private String service;

    @Column(name = "assigned_user_id")
    private UUID assignedUserId;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "converted_at", nullable = false)
    private Instant convertedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ClientEntity() {
    }

    public ClientEntity(UUID id, UUID tenantId, UUID leadId, String name, String email, String phone,
                        String company, String service, UUID assignedUserId, String status,
                        Instant convertedAt, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.leadId = leadId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.company = company;
        this.service = service;
        this.assignedUserId = assignedUserId;
        this.status = status == null ? "ACTIVE" : status;
        this.convertedAt = convertedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getLeadId() { return leadId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getCompany() { return company; }
    public String getService() { return service; }
    public UUID getAssignedUserId() { return assignedUserId; }
    public String getStatus() { return status; }
    public Instant getConvertedAt() { return convertedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
