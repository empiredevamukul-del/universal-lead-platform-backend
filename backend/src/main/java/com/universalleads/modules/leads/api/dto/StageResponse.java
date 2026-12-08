package com.universalleads.modules.leads.api.dto;

import com.universalleads.modules.leads.domain.PipelineStageEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public record StageResponse(
        UUID id,
        UUID pipelineId,
        String name,
        int position,
        boolean closed,
        String color,
        String stageType
) {
    public StageResponse(UUID id, UUID pipelineId, String name, int position, boolean closed, String color) {
        this(id, pipelineId, name, position, closed, color, "OPEN");
    }

    public static StageResponse from(PipelineStageEntity stage) {
        return new StageResponse(stage.getId(), stage.getPipelineId(), stage.getName(), stage.getPosition(),
                stage.isClosed(), stage.getColor(), stage.getStageType());
    }

    public Map<String, Object> toMap() {
        Map<String, Object> values = new HashMap<>();
        values.put("id", id.toString());
        values.put("pipelineId", pipelineId.toString());
        values.put("name", name);
        values.put("position", position);
        values.put("closed", closed);
        values.put("stageType", stageType == null ? "OPEN" : stageType);
        if (color != null) {
            values.put("color", color);
        }
        return values;
    }
}
