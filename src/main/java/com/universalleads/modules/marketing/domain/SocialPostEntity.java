package com.universalleads.modules.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "social_posts")
public class SocialPostEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "post_type", nullable = false)
    private String postType;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "link")
    private String link;

    @Column(name = "impressions", nullable = false)
    private long impressions;

    @Column(name = "reach", nullable = false)
    private long reach;

    @Column(name = "likes", nullable = false)
    private long likes;

    @Column(name = "comments", nullable = false)
    private long comments;

    @Column(name = "shares", nullable = false)
    private long shares;

    @Column(name = "saves", nullable = false)
    private long saves;

    @Column(name = "messages_received", nullable = false)
    private long messagesReceived;

    @Column(name = "remark")
    private String remark;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SocialPostEntity() {
    }

    public SocialPostEntity(UUID id, UUID tenantId, LocalDate entryDate, String postType, String title, String link,
                            long impressions, long reach, long likes, long comments, long shares, long saves,
                            long messagesReceived, String remark, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.entryDate = entryDate;
        this.postType = postType;
        this.title = title;
        this.link = link;
        this.impressions = impressions;
        this.reach = reach;
        this.likes = likes;
        this.comments = comments;
        this.shares = shares;
        this.saves = saves;
        this.messagesReceived = messagesReceived;
        this.remark = remark;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(LocalDate entryDate, String postType, String title, String link, long impressions, long reach,
                       long likes, long comments, long shares, long saves, long messagesReceived, String remark,
                       Instant now) {
        this.entryDate = entryDate;
        this.postType = postType;
        this.title = title;
        this.link = link;
        this.impressions = impressions;
        this.reach = reach;
        this.likes = likes;
        this.comments = comments;
        this.shares = shares;
        this.saves = saves;
        this.messagesReceived = messagesReceived;
        this.remark = remark;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public LocalDate getEntryDate() { return entryDate; }
    public String getPostType() { return postType; }
    public String getTitle() { return title; }
    public String getLink() { return link; }
    public long getImpressions() { return impressions; }
    public long getReach() { return reach; }
    public long getLikes() { return likes; }
    public long getComments() { return comments; }
    public long getShares() { return shares; }
    public long getSaves() { return saves; }
    public long getMessagesReceived() { return messagesReceived; }
    public String getRemark() { return remark; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
