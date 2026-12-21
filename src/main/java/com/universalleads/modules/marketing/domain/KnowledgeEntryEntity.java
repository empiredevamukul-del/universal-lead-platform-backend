package com.universalleads.modules.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "knowledge_entries")
public class KnowledgeEntryEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "category", nullable = false)
    private String category;

    @Column(name = "content", nullable = false)
    private String content;

    @Column(name = "link")
    private String link;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected KnowledgeEntryEntity() {
    }

    public KnowledgeEntryEntity(UUID id, UUID tenantId, String title, String category, String content, String link,
                                Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.title = title;
        this.category = category == null || category.isBlank() ? "General" : category;
        this.content = content == null ? "" : content;
        this.link = link;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String title, String category, String content, String link, Instant now) {
        this.title = title;
        this.category = category == null || category.isBlank() ? "General" : category;
        this.content = content == null ? "" : content;
        this.link = link;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getContent() { return content; }
    public String getLink() { return link; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
