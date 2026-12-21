package com.universalleads.modules.emailmarketing.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class EmailContactDtos {

    private EmailContactDtos() {
    }

    public record EmailContactResponse(
            UUID id, String name, String email, String listName, String campaignName, String status,
            Instant lastSentAt, int opens, int clicks, Instant createdAt, Instant updatedAt
    ) {
    }

    public record EmailCountsResponse(long subscribed, long unsubscribed, long bounced) {
    }

    public record UpsertEmailContactRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            String listName,
            String campaignName,
            String status,
            Instant lastSentAt,
            @Min(0) int opens,
            @Min(0) int clicks
    ) {
    }

    public record ImportRow(
            String name,
            @NotBlank @Email String email,
            String listName,
            String campaignName,
            String status
    ) {
    }

    public record ImportEmailContactsRequest(
            @NotEmpty @Valid List<ImportRow> rows
    ) {
    }

    public record ImportResult(int created, int skippedDuplicates, int failed) {
    }

    public record ChangeEmailStatusRequest(
            @NotBlank String status
    ) {
    }
}
