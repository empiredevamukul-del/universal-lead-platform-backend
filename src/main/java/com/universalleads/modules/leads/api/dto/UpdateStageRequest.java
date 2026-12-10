package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateStageRequest(
        @NotBlank
        @Size(min = 1, max = 80)
        String name,
        @NotNull
        @Min(1)
        Integer position,
        @NotNull
        Boolean closed,
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$")
        String color,
        @Pattern(regexp = "^(OPEN|CONVERTED|LOST)$")
        String stageType
) {
    public UpdateStageRequest(String name, Integer position, Boolean closed, String color) {
        this(name, position, closed, color, null);
    }
}
