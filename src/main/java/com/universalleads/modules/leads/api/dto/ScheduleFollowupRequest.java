package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ScheduleFollowupRequest(
        @NotNull Instant followUpAt,
        @Size(max = 1000) String note
) {
}
