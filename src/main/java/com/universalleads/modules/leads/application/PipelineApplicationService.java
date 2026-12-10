package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.PipelineService;
import com.universalleads.modules.leads.api.dto.CreatePipelineRequest;
import com.universalleads.modules.leads.api.dto.CreateStageRequest;
import com.universalleads.modules.leads.api.dto.PipelineResponse;
import com.universalleads.modules.leads.api.dto.StageResponse;
import com.universalleads.modules.leads.api.dto.UpdateStageRequest;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class PipelineApplicationService implements PipelineService {

    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final Clock clock;

    public PipelineApplicationService(PipelineRepository pipelineRepository,
                                      PipelineStageRepository stageRepository,
                                      AuthorizationService authorizationService,
                                      CurrentContext currentContext,
                                      AuditService auditService,
                                      Clock clock) {
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PipelineResponse> listPipelines() {
        UUID tenantId = requirePermission(Permission.WORKSPACE_READ);
        return pipelineRepository.findByTenantIdAndStatusOrderByNameAsc(tenantId, "ACTIVE").stream()
                .map(pipeline -> new PipelineResponse(
                        pipeline.getId(), pipeline.getName(), pipeline.getStatus(),
                        stageRepository.findByTenantIdAndPipelineIdOrderByPositionAsc(tenantId, pipeline.getId()).stream()
                                .map(PipelineApplicationService::stageResponse)
                                .toList()))
                .toList();
    }

    @Override
    @Transactional
    public PipelineResponse createPipeline(CreatePipelineRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        String name = request.name().trim();
        if (pipelineRepository.existsByTenantIdAndNameIgnoreCase(tenantId, name)) {
            throw AppException.conflict("PIPELINE_NAME_EXISTS", "A pipeline with this name already exists.");
        }
        Instant now = clock.instant();
        PipelineEntity pipeline = pipelineRepository.save(new PipelineEntity(
                UUID.randomUUID(), tenantId, name, "ACTIVE", now, now));
        auditService.record(tenantId, actorId, "PIPELINE_CREATED", "PIPELINE", pipeline.getId(),
                null, Map.of("name", name), correlationOrNull());
        return new PipelineResponse(pipeline.getId(), pipeline.getName(), pipeline.getStatus(), List.of());
    }

    @Override
    @Transactional
    public StageResponse createStage(UUID pipelineId, CreateStageRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        PipelineEntity pipeline = activePipeline(tenantId, pipelineId);
        String name = request.name().trim();
        int position = request.position() != null ? request.position() : nextPosition(tenantId, pipelineId);
        ensureStageNameAvailable(tenantId, pipelineId, name, null);
        if (stageRepository.existsByTenantIdAndPipelineIdAndPosition(tenantId, pipelineId, position)) {
            throw AppException.conflict("STAGE_POSITION_EXISTS", "Another stage already uses this position.");
        }
        Instant now = clock.instant();
        boolean closed = Boolean.TRUE.equals(request.closed());
        PipelineStageEntity stage = stageRepository.save(new PipelineStageEntity(
                UUID.randomUUID(), tenantId, pipelineId, name, position, closed, normalizeColor(request.color()),
                normalizeStageType(request.stageType(), name, closed), now, now));
        auditService.record(tenantId, actorId, "PIPELINE_STAGE_CREATED", "PIPELINE_STAGE", stage.getId(),
                null, Map.of("pipelineId", pipelineId.toString(), "name", name, "position", position), correlationOrNull());
        return stageResponse(stage);
    }

    @Override
    @Transactional
    public StageResponse updateStage(UUID pipelineId, UUID stageId, UpdateStageRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        activePipeline(tenantId, pipelineId);
        PipelineStageEntity stage = stageRepository.findByIdAndTenantIdAndPipelineId(stageId, tenantId, pipelineId)
                .orElseThrow(() -> AppException.notFound("STAGE_NOT_FOUND", "Stage is not available in this pipeline."));
        String name = request.name().trim();
        int position = request.position();
        boolean closed = Boolean.TRUE.equals(request.closed());
        ensureStageNameAvailable(tenantId, pipelineId, name, stageId);
        if (stageRepository.existsByTenantIdAndPipelineIdAndPositionAndIdNot(tenantId, pipelineId, position, stageId)) {
            throw AppException.conflict("STAGE_POSITION_EXISTS", "Another stage already uses this position.");
        }
        Map<String, Object> before = stageResponse(stage).toMap();
        stage.update(name, position, closed, normalizeColor(request.color()),
                normalizeStageType(request.stageType(), name, closed), clock.instant());
        stageRepository.save(stage);
        auditService.record(tenantId, actorId, "PIPELINE_STAGE_UPDATED", "PIPELINE_STAGE", stage.getId(),
                before, stageResponse(stage).toMap(), correlationOrNull());
        return stageResponse(stage);
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private PipelineEntity activePipeline(UUID tenantId, UUID pipelineId) {
        PipelineEntity pipeline = pipelineRepository.findByIdAndTenantId(pipelineId, tenantId)
                .orElseThrow(() -> AppException.notFound("PIPELINE_NOT_FOUND", "Pipeline is not available in this workspace."));
        if (!"ACTIVE".equals(pipeline.getStatus())) {
            throw AppException.unprocessable("PIPELINE_ARCHIVED", "Archived pipelines cannot be configured.");
        }
        return pipeline;
    }

    private int nextPosition(UUID tenantId, UUID pipelineId) {
        return stageRepository.findTopByTenantIdAndPipelineIdOrderByPositionDesc(tenantId, pipelineId)
                .map(stage -> stage.getPosition() + 1)
                .orElse(1);
    }

    private void ensureStageNameAvailable(UUID tenantId, UUID pipelineId, String name, UUID excludedStageId) {
        boolean exists = excludedStageId == null
                ? stageRepository.existsByTenantIdAndPipelineIdAndNameIgnoreCase(tenantId, pipelineId, name)
                : stageRepository.existsByTenantIdAndPipelineIdAndNameIgnoreCaseAndIdNot(
                        tenantId, pipelineId, name, excludedStageId);
        if (exists) {
            throw AppException.conflict("STAGE_NAME_EXISTS", "A stage with this name already exists in the pipeline.");
        }
    }

    private static String normalizeColor(String color) {
        if (color == null || color.isBlank()) {
            return null;
        }
        return color.trim().toUpperCase(Locale.ROOT);
    }

    private static StageResponse stageResponse(PipelineStageEntity stage) {
        return StageResponse.from(stage);
    }

    private static String normalizeStageType(String stageType, String name, boolean closed) {
        if (stageType != null && !stageType.isBlank()) {
            return stageType.trim().toUpperCase(Locale.ROOT);
        }
        if (name != null && "converted".equalsIgnoreCase(name.trim())) {
            return "CONVERTED";
        }
        if (name != null && "lost".equalsIgnoreCase(name.trim())) {
            return "LOST";
        }
        return "OPEN";
    }

    private UUID correlationOrNull() {
        try {
            return UUID.fromString(com.universalleads.common.security.CorrelationContext.get());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
