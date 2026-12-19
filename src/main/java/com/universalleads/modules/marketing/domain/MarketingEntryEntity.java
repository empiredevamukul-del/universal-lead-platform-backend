package com.universalleads.modules.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "marketing_entries")
public class MarketingEntryEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "channel", nullable = false)
    private String channel;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "campaign_name", nullable = false)
    private String campaignName;

    @Column(name = "daily_budget", nullable = false)
    private BigDecimal dailyBudget;

    @Column(name = "daily_spend", nullable = false)
    private BigDecimal dailySpend;

    @Column(name = "impressions", nullable = false)
    private long impressions;

    @Column(name = "clicks", nullable = false)
    private long clicks;

    @Column(name = "leads", nullable = false)
    private long leads;

    @Column(name = "remark")
    private String remark;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MarketingEntryEntity() {
    }

    public MarketingEntryEntity(UUID id, UUID tenantId, String channel, LocalDate entryDate, String campaignName,
                                BigDecimal dailyBudget, BigDecimal dailySpend, long impressions, long clicks,
                                long leads, String remark, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.channel = channel;
        this.entryDate = entryDate;
        this.campaignName = campaignName;
        this.dailyBudget = dailyBudget == null ? BigDecimal.ZERO : dailyBudget;
        this.dailySpend = dailySpend == null ? BigDecimal.ZERO : dailySpend;
        this.impressions = impressions;
        this.clicks = clicks;
        this.leads = leads;
        this.remark = remark;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(LocalDate entryDate, String campaignName, BigDecimal dailyBudget, BigDecimal dailySpend,
                       long impressions, long clicks, long leads, String remark, Instant now) {
        this.entryDate = entryDate;
        this.campaignName = campaignName;
        this.dailyBudget = dailyBudget == null ? BigDecimal.ZERO : dailyBudget;
        this.dailySpend = dailySpend == null ? BigDecimal.ZERO : dailySpend;
        this.impressions = impressions;
        this.clicks = clicks;
        this.leads = leads;
        this.remark = remark;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getChannel() { return channel; }
    public LocalDate getEntryDate() { return entryDate; }
    public String getCampaignName() { return campaignName; }
    public BigDecimal getDailyBudget() { return dailyBudget; }
    public BigDecimal getDailySpend() { return dailySpend; }
    public long getImpressions() { return impressions; }
    public long getClicks() { return clicks; }
    public long getLeads() { return leads; }
    public String getRemark() { return remark; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
