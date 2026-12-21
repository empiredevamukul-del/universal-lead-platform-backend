package com.universalleads.modules.visitingcards.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class VisitingCardDtos {

    private VisitingCardDtos() {
    }

    public record VisitingCardResponse(
            UUID id, UUID userId, String slug, String name, String designation, String company,
            String phone, String whatsappNumber, String email, String website, String officeAddress,
            String linkedinUrl, String photoData, String theme, boolean active,
            Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertVisitingCardRequest(
            UUID userId,
            @NotBlank String name,
            String designation,
            @NotBlank String company,
            String phone,
            String whatsappNumber,
            String email,
            String website,
            String officeAddress,
            String linkedinUrl,
            @Size(max = 2_000_000) String photoData,
            String theme,
            Boolean active
    ) {
    }

    public record ToggleActiveRequest(boolean active) {
    }
}
