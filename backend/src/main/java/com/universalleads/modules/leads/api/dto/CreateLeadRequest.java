package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateLeadRequest(
        @NotBlank
        @Size(min = 2, max = 200)
        String name,
        @Size(max = 40)
        String phone,
        @Email
        @Size(max = 254)
        String email,
        @NotNull
        UUID pipelineId,
        @NotNull
        UUID stageId,
        UUID ownerId,
        @DecimalMin(value = "0", inclusive = true)
        BigDecimal budgetMin,
        @DecimalMin(value = "0", inclusive = true)
        BigDecimal budgetMax,
        @Pattern(regexp = "^[A-Z]{3}$")
        String currency,
        @Size(max = 500)
        String preferredLocation
) {
}
