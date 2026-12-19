package com.universalleads.modules.marketing.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class MarketingDtos {

    private MarketingDtos() {
    }

    public record MarketingEntryResponse(
            UUID id, String channel, LocalDate entryDate, String campaignName,
            BigDecimal dailyBudget, BigDecimal dailySpend, long impressions, long clicks,
            long leads, String remark, Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertMarketingEntryRequest(
            @NotNull LocalDate entryDate,
            @NotBlank String campaignName,
            @DecimalMin("0") BigDecimal dailyBudget,
            @DecimalMin("0") BigDecimal dailySpend,
            @Min(0) long impressions,
            @Min(0) long clicks,
            @Min(0) long leads,
            String remark
    ) {
    }

    public record SocialPostResponse(
            UUID id, LocalDate entryDate, String postType, String title, String link,
            long impressions, long reach, long likes, long comments, long shares, long saves,
            long messagesReceived, String remark, Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertSocialPostRequest(
            @NotNull LocalDate entryDate,
            @NotBlank String postType,
            @NotBlank String title,
            String link,
            @Min(0) long impressions,
            @Min(0) long reach,
            @Min(0) long likes,
            @Min(0) long comments,
            @Min(0) long shares,
            @Min(0) long saves,
            @Min(0) long messagesReceived,
            String remark
    ) {
    }

    public record KnowledgeEntryResponse(
            UUID id, String title, String category, String content, String link,
            Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertKnowledgeEntryRequest(
            @NotBlank String title,
            String category,
            String content,
            String link
    ) {
    }
}
