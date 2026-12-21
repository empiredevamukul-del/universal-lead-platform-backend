package com.universalleads.modules.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "whatsapp_settings")
public class WhatsAppSettingsEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "phone_number_id")
    private String phoneNumberId;

    @Column(name = "waba_id")
    private String wabaId;

    @Column(name = "access_token")
    private String accessToken;

    @Column(name = "webhook_verify_token")
    private String webhookVerifyToken;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WhatsAppSettingsEntity() {
    }

    public WhatsAppSettingsEntity(UUID id, UUID tenantId, String phoneNumberId, String wabaId, String accessToken,
                                  String webhookVerifyToken, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.phoneNumberId = phoneNumberId;
        this.wabaId = wabaId;
        this.accessToken = accessToken;
        this.webhookVerifyToken = webhookVerifyToken;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String phoneNumberId, String wabaId, String accessToken, String webhookVerifyToken, Instant now) {
        if (phoneNumberId != null) this.phoneNumberId = phoneNumberId.isBlank() ? null : phoneNumberId.trim();
        if (wabaId != null) this.wabaId = wabaId.isBlank() ? null : wabaId.trim();
        if (accessToken != null && !accessToken.isBlank()) this.accessToken = accessToken.trim();
        if (webhookVerifyToken != null) this.webhookVerifyToken = webhookVerifyToken.isBlank() ? null : webhookVerifyToken.trim();
        this.updatedAt = now;
    }

    public boolean isSandbox() {
        return accessToken == null || accessToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getPhoneNumberId() { return phoneNumberId; }
    public String getWabaId() { return wabaId; }
    public String getAccessToken() { return accessToken; }
    public String getWebhookVerifyToken() { return webhookVerifyToken; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
