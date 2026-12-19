package com.universalleads.modules.capartners.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class CaPartnerDtos {

    private CaPartnerDtos() {
    }

    public record CaPartnerResponse(
            UUID id, String name, String firmName, String email, String phone, String city,
            String specialization, String icaiNumber, String status, String notes,
            long leadsReferred, long clientsConverted,
            BigDecimal commissionEarned, BigDecimal commissionPending, BigDecimal commissionPaid,
            Instant createdAt, Instant updatedAt
    ) {
    }

    public record CaPartnerCountsResponse(long all, long active, long prospect, long inactive) {
    }

    public record UpsertCaPartnerRequest(
            @NotBlank String name,
            String firmName,
            String email,
            String phone,
            String city,
            String specialization,
            String icaiNumber,
            String status,
            String notes
    ) {
    }

    public record CaCommissionResponse(
            UUID id, UUID partnerId, UUID leadId, String clientName, LocalDate entryDate,
            BigDecimal amount, String status, String remark, Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertCaCommissionRequest(
            UUID leadId,
            @NotBlank String clientName,
            @NotNull LocalDate entryDate,
            @DecimalMin("0") BigDecimal amount,
            String status,
            String remark
    ) {
    }

    public record ReferredLeadResponse(
            UUID id, String name, String email, String phone, String company,
            String stageName, String stageType, String ownerName, Instant createdAt
    ) {
    }
}
