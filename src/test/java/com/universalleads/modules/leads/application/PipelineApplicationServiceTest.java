package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.leads.api.dto.CreateStageRequest;
import com.universalleads.modules.leads.api.dto.UpdateStageRequest;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineApplicationServiceTest {

    @Mock
    private PipelineRepository pipelineRepository;
    @Mock
    private PipelineStageRepository stageRepository;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private CurrentContext currentContext;
    @Mock
    private AuditService auditService;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private PipelineApplicationService service;

    @BeforeEach
    void setUp() {
        service = new PipelineApplicationService(pipelineRepository, stageRepository,
                authorizationService, currentContext, auditService, clock);
    }

    @Test
    void stageCreationRejectsPipelineFromAnotherTenant() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID foreignPipelineId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(pipelineRepository.findByIdAndTenantId(foreignPipelineId, tenantId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createStage(foreignPipelineId,
                new CreateStageRequest("New", 1, false, null)))
                .isInstanceOf(AppException.class);

        verify(stageRepository, never()).save(any());
    }

    @Test
    void stageCreationAppendsWhenPositionIsOmitted() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID pipelineId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(pipelineRepository.findByIdAndTenantId(pipelineId, tenantId))
                .thenReturn(Optional.of(new PipelineEntity(
                        pipelineId, tenantId, "Sales", "ACTIVE", clock.instant(), clock.instant())));
        when(stageRepository.findTopByTenantIdAndPipelineIdOrderByPositionDesc(tenantId, pipelineId))
                .thenReturn(Optional.of(new PipelineStageEntity(
                        UUID.randomUUID(), tenantId, pipelineId, "New", 2, false, null,
                        clock.instant(), clock.instant())));
        when(stageRepository.save(any(PipelineStageEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var stage = service.createStage(pipelineId, new CreateStageRequest("Qualified", null, true, "#123ABC"));

        assertThat(stage.position()).isEqualTo(3);
        assertThat(stage.closed()).isTrue();
        assertThat(stage.color()).isEqualTo("#123ABC");
    }

    @Test
    void stageUpdateRejectsStageFromAnotherPipeline() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID pipelineId = UUID.randomUUID();
        UUID foreignStageId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(pipelineRepository.findByIdAndTenantId(pipelineId, tenantId))
                .thenReturn(Optional.of(new PipelineEntity(
                        pipelineId, tenantId, "Sales", "ACTIVE", clock.instant(), clock.instant())));
        when(stageRepository.findByIdAndTenantIdAndPipelineId(foreignStageId, tenantId, pipelineId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStage(pipelineId, foreignStageId,
                new UpdateStageRequest("Renamed", 1, false, null)))
                .isInstanceOf(AppException.class);
    }

    private void stubContext(UUID tenantId, UUID actorId) {
        when(currentContext.requireActiveTenantId()).thenReturn(tenantId);
        when(currentContext.requireUserId()).thenReturn(actorId);
    }
}
