package com.universalleads.modules.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "whatsapp_contacts")
public class WhatsAppContactEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "lead_id")
    private UUID leadId;

    @Column(name = "assigned_user_id")
    private UUID assignedUserId;

    @Column(name = "do_not_contact", nullable = false)
    private boolean doNotContact;

    @Column(name = "tags", nullable = false)
    private String tags;

    @Column(name = "last_customer_message_at")
    private Instant lastCustomerMessageAt;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "unread_count", nullable = false)
    private int unreadCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WhatsAppContactEntity() {
    }

    public WhatsAppContactEntity(UUID id, UUID tenantId, String phone, String displayName, UUID leadId,
                                 UUID assignedUserId, boolean doNotContact, String tags,
                                 Instant lastCustomerMessageAt, Instant lastMessageAt, int unreadCount,
                                 Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.phone = phone;
        this.displayName = displayName;
        this.leadId = leadId;
        this.assignedUserId = assignedUserId;
        this.doNotContact = doNotContact;
        this.tags = tags == null ? "" : tags;
        this.lastCustomerMessageAt = lastCustomerMessageAt;
        this.lastMessageAt = lastMessageAt;
        this.unreadCount = unreadCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void touchIncoming(String name, Instant now) {
        if (name != null && !name.isBlank()) this.displayName = name;
        this.lastCustomerMessageAt = now;
        this.lastMessageAt = now;
        this.unreadCount++;
        this.updatedAt = now;
    }

    public void touchOutgoing(Instant now) {
        this.lastMessageAt = now;
        this.updatedAt = now;
    }

    public void markRead(Instant now) {
        this.unreadCount = 0;
        this.updatedAt = now;
    }

    public void linkLead(UUID leadId, Instant now) {
        this.leadId = leadId;
        this.updatedAt = now;
    }

    public void assign(UUID userId, Instant now) {
        this.assignedUserId = userId;
        this.updatedAt = now;
    }

    public void markDoNotContact(Instant now) {
        this.doNotContact = true;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getPhone() { return phone; }
    public String getDisplayName() { return displayName; }
    public UUID getLeadId() { return leadId; }
    public UUID getAssignedUserId() { return assignedUserId; }
    public boolean isDoNotContact() { return doNotContact; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags == null ? "" : tags; }
    public Instant getLastCustomerMessageAt() { return lastCustomerMessageAt; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public int getUnreadCount() { return unreadCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
