package com.universalleads.modules.leads.application;

import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.identity.api.WorkspaceCreatedEvent;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultPipelineProvisionerTest {

    @Mock
    private PipelineRepository pipelineRepository;
    @Mock
    private PipelineStageRepository stageRepository;
    @Mock
    private AuditService auditService;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private DefaultPipelineProvisioner provisioner;

    @BeforeEach
    void setUp() {
        provisioner = new DefaultPipelineProvisioner(pipelineRepository, stageRepository, auditService, clock,
                "Sales", "New,Qualified,Proposal,Negotiation,Converted,Lost", "Converted,Lost");
    }

    @Test
    void createsConfiguredPipelineAndStagesForNewWorkspace() {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        when(pipelineRepository.save(any(PipelineEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        provisioner.onWorkspaceCreated(new WorkspaceCreatedEvent(
                tenantId, ownerId, "Workspace", "workspace", "Asia/Kolkata", "en-IN", clock.instant()));

        ArgumentCaptor<PipelineEntity> pipeline = ArgumentCaptor.forClass(PipelineEntity.class);
        verify(pipelineRepository).save(pipeline.capture());
        assertThat(pipeline.getValue().getTenantId()).isEqualTo(tenantId);
        assertThat(pipeline.getValue().getName()).isEqualTo("Sales");

        ArgumentCaptor<PipelineStageEntity> stages = ArgumentCaptor.forClass(PipelineStageEntity.class);
        verify(stageRepository, org.mockito.Mockito.times(6)).save(stages.capture());
        List<PipelineStageEntity> savedStages = stages.getAllValues();
        assertThat(savedStages).extracting(PipelineStageEntity::getName)
                .containsExactly("New", "Qualified", "Proposal", "Negotiation", "Converted", "Lost");
        assertThat(savedStages).filteredOn(PipelineStageEntity::isClosed)
                .extracting(PipelineStageEntity::getName)
                .containsExactly("Converted", "Lost");
        verify(auditService).record(tenantId, ownerId, "PIPELINE_PROVISIONED", "PIPELINE",
                pipeline.getValue().getId(), null, java.util.Map.of("name", "Sales", "stageCount", 6), null);
    }

    @Test
    void doesNotDuplicatePipelineWhenProvisioningIsReplayed() {
        UUID tenantId = UUID.randomUUID();
        when(pipelineRepository.existsByTenantIdAndNameIgnoreCase(tenantId, "Sales")).thenReturn(true);

        provisioner.onWorkspaceCreated(new WorkspaceCreatedEvent(
                tenantId, UUID.randomUUID(), "Workspace", "workspace", "Asia/Kolkata", "en-IN", clock.instant()));

        verify(pipelineRepository, never()).save(any());
        verify(stageRepository, never()).save(any());
    }
}
