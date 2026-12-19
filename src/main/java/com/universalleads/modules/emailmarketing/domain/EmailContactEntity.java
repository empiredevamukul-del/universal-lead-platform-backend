package com.universalleads.modules.emailmarketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_contacts")
public class EmailContactEntity {

    public static final String STATUS_SUBSCRIBED = "SUBSCRIBED";
    public static final String STATUS_UNSUBSCRIBED = "UNSUBSCRIBED";
    public static final String STATUS_BOUNCED = "BOUNCED";

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "list_name", nullable = false)
    private String listName;

    @Column(name = "campaign_name")
    private String campaignName;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "last_sent_at")
    private Instant lastSentAt;

    @Column(name = "opens", nullable = false)
    private int opens;

    @Column(name = "clicks", nullable = false)
    private int clicks;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EmailContactEntity() {
    }

    public EmailContactEntity(UUID id, UUID tenantId, String name, String email, String listName,
                              String campaignName, String status, Instant lastSentAt, int opens, int clicks,
                              Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.email = email;
        this.listName = listName == null || listName.isBlank() ? "General" : listName;
        this.campaignName = campaignName;
        this.status = status == null ? STATUS_SUBSCRIBED : status;
        this.lastSentAt = lastSentAt;
        this.opens = opens;
        this.clicks = clicks;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String name, String email, String listName, String campaignName, String status,
                       Instant lastSentAt, int opens, int clicks, Instant now) {
        this.name = name;
        this.email = email;
        this.listName = listName == null || listName.isBlank() ? "General" : listName;
        this.campaignName = campaignName;
        this.status = status;
        this.lastSentAt = lastSentAt;
        this.opens = opens;
        this.clicks = clicks;
        this.updatedAt = now;
    }

    public void changeStatus(String status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getListName() { return listName; }
    public String getCampaignName() { return campaignName; }
    public String getStatus() { return status; }
    public Instant getLastSentAt() { return lastSentAt; }
    public int getOpens() { return opens; }
    public int getClicks() { return clicks; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
