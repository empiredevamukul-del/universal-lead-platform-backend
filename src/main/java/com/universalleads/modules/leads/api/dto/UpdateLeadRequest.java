package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UpdateLeadRequest(
        @Size(min = 2, max = 150)
        String name,
        @Size(max = 40)
        String phone,
        @Email
        @Size(max = 254)
        String email,
        @DecimalMin(value = "0", inclusive = true)
        BigDecimal budgetMin,
        @DecimalMin(value = "0", inclusive = true)
        BigDecimal budgetMax,
        @Pattern(regexp = "^[A-Z]{3}$")
        String currency,
        @Size(max = 500)
        String preferredLocation,
        @Size(max = 200)
        String company,
        UUID sourceId,
        UUID campaignId,
        @Pattern(regexp = "^(LOW|MEDIUM|HIGH)$")
        String priority,
        Instant nextFollowupAt,
        @Size(max = 200)
        String site,
        java.util.UUID referredByPartnerId
) {
    public UpdateLeadRequest(String name, String phone, String email, BigDecimal budgetMin, BigDecimal budgetMax,
                             String currency, String preferredLocation) {
        this(name, phone, email, budgetMin, budgetMax, currency, preferredLocation,
                null, null, null, null, null, null, null);
    }
}
