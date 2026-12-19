package com.universalleads.modules.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "whatsapp_messages")
public class WhatsAppMessageEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "contact_id", nullable = false)
    private UUID contactId;

    @Column(name = "direction", nullable = false)
    private String direction;

    @Column(name = "body", nullable = false)
    private String body;

    @Column(name = "media_type", nullable = false)
    private String mediaType;

    @Column(name = "media_url", columnDefinition = "text")
    private String mediaUrl;

    @Column(name = "media_name")
    private String mediaName;

    @Column(name = "wa_message_id")
    private String waMessageId;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "send_error")
    private String sendError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WhatsAppMessageEntity() {
    }

    public WhatsAppMessageEntity(UUID id, UUID tenantId, UUID contactId, String direction, String body,
                                 String mediaType, String mediaUrl, String mediaName, String waMessageId,
                                 String status, String sendError, Instant createdAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.contactId = contactId;
        this.direction = direction;
        this.body = body == null ? "" : body;
        this.mediaType = mediaType == null ? "TEXT" : mediaType;
        this.mediaUrl = mediaUrl;
        this.mediaName = mediaName;
        this.waMessageId = waMessageId;
        this.status = status == null ? "RECEIVED" : status;
        this.sendError = sendError;
        this.createdAt = createdAt;
    }

    public void updateStatus(String status, String error) {
        this.status = status;
        if (error != null) this.sendError = error;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getContactId() { return contactId; }
    public String getDirection() { return direction; }
    public String getBody() { return body; }
    public String getMediaType() { return mediaType; }
    public String getMediaUrl() { return mediaUrl; }
    public String getMediaName() { return mediaName; }
    public String getWaMessageId() { return waMessageId; }
    public String getStatus() { return status; }
    public String getSendError() { return sendError; }
    public Instant getCreatedAt() { return createdAt; }
}
