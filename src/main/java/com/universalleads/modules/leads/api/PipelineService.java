package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.CreatePipelineRequest;
import com.universalleads.modules.leads.api.dto.CreateStageRequest;
import com.universalleads.modules.leads.api.dto.PipelineResponse;
import com.universalleads.modules.leads.api.dto.StageResponse;
import com.universalleads.modules.leads.api.dto.UpdateStageRequest;

import java.util.List;
import java.util.UUID;

public interface PipelineService {

    List<PipelineResponse> listPipelines();

    PipelineResponse createPipeline(CreatePipelineRequest request);

    StageResponse createStage(UUID pipelineId, CreateStageRequest request);

    StageResponse updateStage(UUID pipelineId, UUID stageId, UpdateStageRequest request);
}
