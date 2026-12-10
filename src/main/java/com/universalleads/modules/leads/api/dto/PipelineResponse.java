package com.universalleads.modules.leads.api.dto;

import java.util.List;
import java.util.UUID;

public record PipelineResponse(
        UUID id,
        String name,
        String status,
        List<StageResponse> stages
) {
}
