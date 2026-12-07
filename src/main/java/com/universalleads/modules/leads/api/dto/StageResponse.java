package com.universalleads.modules.leads.api.dto;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public record StageResponse(
        UUID id,
        UUID pipelineId,
        String name,
        int position,
        boolean closed,
        String color
) {
    public Map<String, Object> toMap() {
        Map<String, Object> values = new HashMap<>();
        values.put("id", id.toString());
        values.put("pipelineId", pipelineId.toString());
        values.put("name", name);
        values.put("position", position);
        values.put("closed", closed);
        if (color != null) {
            values.put("color", color);
        }
        return values;
    }
}
