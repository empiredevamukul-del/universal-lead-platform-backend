package com.universalleads.modules.visitingcards.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "visiting_cards")
public class VisitingCardEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "slug", nullable = false)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "designation")
    private String designation;

    @Column(name = "company", nullable = false)
    private String company;

    @Column(name = "phone")
    private String phone;

    @Column(name = "whatsapp_number")
    private String whatsappNumber;

    @Column(name = "email")
    private String email;

    @Column(name = "website")
    private String website;

    @Column(name = "office_address")
    private String officeAddress;

    @Column(name = "linkedin_url")
    private String linkedinUrl;

    @Column(name = "photo_data", columnDefinition = "text")
    private String photoData;

    @Column(name = "theme", nullable = false)
    private String theme;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VisitingCardEntity() {
    }

    public VisitingCardEntity(UUID id, UUID tenantId, UUID userId, String slug, String name, String designation,
                              String company, String phone, String whatsappNumber, String email, String website,
                              String officeAddress, String linkedinUrl, String photoData, String theme,
                              boolean active, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.userId = userId;
        this.slug = slug;
        this.name = name;
        this.designation = designation;
        this.company = company;
        this.phone = phone;
        this.whatsappNumber = whatsappNumber;
        this.email = email;
        this.website = website;
        this.officeAddress = officeAddress;
        this.linkedinUrl = linkedinUrl;
        this.photoData = photoData;
        this.theme = theme == null ? "classic" : theme;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(UUID userId, String name, String designation, String company, String phone,
                       String whatsappNumber, String email, String website, String officeAddress,
                       String linkedinUrl, String photoData, String theme, boolean active, Instant now) {
        this.userId = userId;
        this.name = name;
        this.designation = designation;
        this.company = company;
        this.phone = phone;
        this.whatsappNumber = whatsappNumber;
        this.email = email;
        this.website = website;
        this.officeAddress = officeAddress;
        this.linkedinUrl = linkedinUrl;
        this.photoData = photoData;
        this.theme = theme == null ? "classic" : theme;
        this.active = active;
        this.updatedAt = now;
    }

    public void setActive(boolean active, Instant now) {
        this.active = active;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getUserId() { return userId; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getDesignation() { return designation; }
    public String getCompany() { return company; }
    public String getPhone() { return phone; }
    public String getWhatsappNumber() { return whatsappNumber; }
    public String getEmail() { return email; }
    public String getWebsite() { return website; }
    public String getOfficeAddress() { return officeAddress; }
    public String getLinkedinUrl() { return linkedinUrl; }
    public String getPhotoData() { return photoData; }
    public String getTheme() { return theme; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
