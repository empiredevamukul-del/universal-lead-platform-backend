package com.universalleads.modules.capartners.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ca_partners")
public class CaPartnerEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "firm_name")
    private String firmName;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "city")
    private String city;

    @Column(name = "specialization")
    private String specialization;

    @Column(name = "icai_number")
    private String icaiNumber;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "notes")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CaPartnerEntity() {
    }

    public CaPartnerEntity(UUID id, UUID tenantId, String name, String firmName, String email, String phone,
                           String city, String specialization, String icaiNumber, String status, String notes,
                           Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.firmName = firmName;
        this.email = email;
        this.phone = phone;
        this.city = city;
        this.specialization = specialization;
        this.icaiNumber = icaiNumber;
        this.status = status == null ? "ACTIVE" : status;
        this.notes = notes;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String name, String firmName, String email, String phone, String city,
                       String specialization, String icaiNumber, String status, String notes, Instant now) {
        this.name = name;
        this.firmName = firmName;
        this.email = email;
        this.phone = phone;
        this.city = city;
        this.specialization = specialization;
        this.icaiNumber = icaiNumber;
        this.status = status;
        this.notes = notes;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getFirmName() { return firmName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getCity() { return city; }
    public String getSpecialization() { return specialization; }
    public String getIcaiNumber() { return icaiNumber; }
    public String getStatus() { return status; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
