package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.CreatePipelineRequest;
import com.universalleads.modules.leads.api.dto.CreateStageRequest;
import com.universalleads.modules.leads.api.dto.PipelineResponse;
import com.universalleads.modules.leads.api.dto.StageResponse;
import com.universalleads.modules.leads.api.dto.UpdateStageRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Pipelines", description = "Tenant-configurable pipelines and stages in the active workspace.")
@RestController
@RequestMapping("/api/v1/pipelines")
@SecurityRequirement(name = "sessionCookie")
public class PipelineController {

    private final PipelineService pipelineService;

    public PipelineController(PipelineService pipelineService) {
        this.pipelineService = pipelineService;
    }

    @Operation(summary = "List active pipelines with their ordered stages.")
    @GetMapping
    public List<PipelineResponse> list() {
        return pipelineService.listPipelines();
    }

    @Operation(summary = "Create a pipeline in the active workspace.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PipelineResponse createPipeline(@Valid @RequestBody CreatePipelineRequest request) {
        return pipelineService.createPipeline(request);
    }

    @Operation(summary = "Add a stage to a pipeline. Omit position to append it.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{pipelineId}/stages")
    @ResponseStatus(HttpStatus.CREATED)
    public StageResponse createStage(@PathVariable UUID pipelineId,
                                     @Valid @RequestBody CreateStageRequest request) {
        return pipelineService.createStage(pipelineId, request);
    }

    @Operation(summary = "Rename, reposition or close a stage.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{pipelineId}/stages/{stageId}")
    public StageResponse updateStage(@PathVariable UUID pipelineId,
                                     @PathVariable UUID stageId,
                                     @Valid @RequestBody UpdateStageRequest request) {
        return pipelineService.updateStage(pipelineId, stageId, request);
    }
}
