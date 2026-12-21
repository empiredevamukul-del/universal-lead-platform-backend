package com.universalleads.modules.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "whatsapp_templates")
public class WhatsAppTemplateEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "category", nullable = false)
    private String category;

    @Column(name = "language", nullable = false)
    private String language;

    @Column(name = "body", nullable = false)
    private String body;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WhatsAppTemplateEntity() {
    }

    public WhatsAppTemplateEntity(UUID id, UUID tenantId, String name, String category, String language,
                                  String body, String status, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.category = category == null ? "Utility" : category;
        this.language = language == null || language.isBlank() ? "en" : language;
        this.body = body == null ? "" : body;
        this.status = status == null ? "DRAFT" : status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String name, String category, String language, String body, String status, Instant now) {
        this.name = name;
        this.category = category;
        this.language = language;
        this.body = body;
        this.status = status;
        this.updatedAt = now;
    }

    public void setStatus(String status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getLanguage() { return language; }
    public String getBody() { return body; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
