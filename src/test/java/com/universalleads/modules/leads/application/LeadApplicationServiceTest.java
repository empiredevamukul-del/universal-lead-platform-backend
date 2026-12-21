package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.LeadQuery;
import com.universalleads.modules.leads.api.dto.AssignLeadRequest;
import com.universalleads.modules.leads.api.dto.CreateLeadRequest;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.CampaignRepository;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeadApplicationServiceTest {

    @Mock
    private LeadRepository leadRepository;
    @Mock
    private LeadActivityRepository activityRepository;
    @Mock
    private PipelineRepository pipelineRepository;
    @Mock
    private PipelineStageRepository stageRepository;
    @Mock
    private LeadSourceRepository sourceRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private AssignmentService assignmentService;
    @Mock
    private SourceCampaignService sourceCampaignService;
    @Mock
    private MembershipLookup membershipLookup;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private CurrentContext currentContext;
    @Mock
    private AuditService auditService;
    @Mock
    private com.universalleads.modules.followups.infrastructure.FollowUpRepository followUpRepository;
    @Mock
    private com.universalleads.modules.clients.infrastructure.ClientRepository clientRepository;
    @Mock
    private com.universalleads.modules.capartners.infrastructure.CaPartnerRepository caPartnerRepository;
    @Mock
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private LeadApplicationService service;

    @BeforeEach
    void setUp() {
        service = new LeadApplicationService(leadRepository, activityRepository, pipelineRepository,
                stageRepository, sourceRepository, campaignRepository, membershipLookup,
                new LeadAccessPolicy(membershipLookup),
                authorizationService, currentContext, auditService, assignmentService,
                sourceCampaignService, followUpRepository, clientRepository, caPartnerRepository, eventPublisher, clock);
    }

    @Test
    void createWithExplicitOwnerRecordsActivityAndNormalizesPhone() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID pipelineId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(pipelineRepository.findByIdAndTenantId(pipelineId, tenantId))
                .thenReturn(Optional.of(pipeline(tenantId, pipelineId)));
        when(stageRepository.findByIdAndTenantIdAndPipelineId(stageId, tenantId, pipelineId))
                .thenReturn(Optional.of(stage(tenantId, pipelineId, stageId)));
        when(leadRepository.save(any(LeadEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeadResponse response = service.create(new CreateLeadRequest(
                "  Ravi Sharma  ", "98765 43210", "Ravi@Example.com", pipelineId, stageId,
                actorId, new BigDecimal("1000000"), new BigDecimal("2000000"), null, "Pune"));

        assertThat(response.name()).isEqualTo("Ravi Sharma");
        assertThat(response.ownerId()).isEqualTo(actorId);
        assertThat(response.phone()).isEqualTo("+919876543210");
        assertThat(response.email()).isEqualTo("ravi@example.com");
        assertThat(response.tenantId()).isEqualTo(tenantId);
        assertThat(response.currency()).isEqualTo("INR");
        assertThat(response.status()).isEqualTo("ACTIVE");

        ArgumentCaptor<LeadActivityEntity> activity = ArgumentCaptor.forClass(LeadActivityEntity.class);
        verify(activityRepository).save(activity.capture());
        assertThat(activity.getValue().getAction()).isEqualTo("LEAD_CREATED");
        assertThat(activity.getValue().getTenantId()).isEqualTo(tenantId);
    }

    @Test
    void createWithoutOwnerDelegatesToRoundRobinAssignment() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID pipelineId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(pipelineRepository.findByIdAndTenantId(pipelineId, tenantId))
                .thenReturn(Optional.of(pipeline(tenantId, pipelineId)));
        when(stageRepository.findByIdAndTenantIdAndPipelineId(stageId, tenantId, pipelineId))
                .thenReturn(Optional.of(stage(tenantId, pipelineId, stageId)));
        when(leadRepository.save(any(LeadEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LeadResponse response = service.create(new CreateLeadRequest(
                "Ravi Sharma", "9876543210", "ravi@example.com", pipelineId, stageId,
                null, null, null, null, null));

        assertThat(response.ownerId()).isNull();
        verify(assignmentService).tryAssign(eq(tenantId), any(LeadEntity.class), eq(actorId));
    }

    @Test
    void createRejectsStageThatDoesNotBelongToPipelineOrTenant() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID pipelineId = UUID.randomUUID();
        UUID foreignStageId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(pipelineRepository.findByIdAndTenantId(pipelineId, tenantId))
                .thenReturn(Optional.of(pipeline(tenantId, pipelineId)));
        when(stageRepository.findByIdAndTenantIdAndPipelineId(foreignStageId, tenantId, pipelineId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateLeadRequest(
                "Ravi Sharma", null, null, pipelineId, foreignStageId,
                null, null, null, null, null)))
                .isInstanceOf(AppException.class);

        verify(leadRepository, never()).save(any());
    }

    @Test
    void getCannotReadLeadOwnedByAnotherTenant() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID foreignLeadId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(leadRepository.findByIdAndTenantIdAndStatus(foreignLeadId, tenantId, "ACTIVE"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(foreignLeadId)).isInstanceOf(AppException.class);
        verify(leadRepository).findByIdAndTenantIdAndStatus(foreignLeadId, tenantId, "ACTIVE");
    }

    @Test
    void assignmentRequiresExplicitPermission() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID leadId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        doThrow(AppException.forbidden("FORBIDDEN", "denied"))
                .when(authorizationService).requirePermission(actorId, tenantId, Permission.LEAD_ASSIGN);

        assertThatThrownBy(() -> service.assign(leadId, new AssignLeadRequest(UUID.randomUUID())))
                .isInstanceOf(AppException.class);
        verify(leadRepository, never()).findByIdAndTenantIdAndStatus(any(), any(), any());
    }

    @Test
    void assignRejectsOwnerWhoIsNotAnActiveMember() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID leadId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(leadRepository.findByIdAndTenantIdAndStatus(leadId, tenantId, "ACTIVE"))
                .thenReturn(Optional.of(existingLead(tenantId, leadId)));
        when(membershipLookup.isActiveMember(strangerId, tenantId)).thenReturn(false);

        assertThatThrownBy(() -> service.assign(leadId, new AssignLeadRequest(strangerId)))
                .isInstanceOf(AppException.class);
        verify(leadRepository, never()).save(any());
    }

    @Test
    void listUsesServerSideTenantScopeAndClampsPageSize() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(leadRepository.searchV2(eq(tenantId), eq(""), eq(""), anyCollection(), eq(false), anyCollection(),
                eq(false), anyCollection(), eq(false), anyCollection(), eq(false), eq(false), eq(false),
                any(), any(), eq(false), any(), eq("createdDesc"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        var result = service.list(new LeadQuery(-1, 500, null, null, null, false));

        assertThat(result.items()).isEmpty();
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(leadRepository).searchV2(eq(tenantId), eq(""), eq(""), anyCollection(), eq(false), anyCollection(),
                eq(false), anyCollection(), eq(false), anyCollection(), eq(false), eq(false), eq(false),
                any(), any(), eq(false), any(), eq("createdDesc"), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void employeeCannotReadLeadAssignedToAnotherUser() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID leadId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(membershipLookup.activeRole(actorId, tenantId)).thenReturn(Optional.of("EMPLOYEE"));
        when(leadRepository.findByIdAndTenantIdAndStatus(leadId, tenantId, "ACTIVE"))
                .thenReturn(Optional.of(existingLead(tenantId, leadId)));

        assertThatThrownBy(() -> service.get(leadId)).isInstanceOf(AppException.class);
    }

    @Test
    void employeeListIsRestrictedToAssignedLeads() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(membershipLookup.activeRole(actorId, tenantId)).thenReturn(Optional.of("EMPLOYEE"));
        when(leadRepository.searchV2(eq(tenantId), eq(""), eq(""), anyCollection(), eq(false), anyCollection(),
                eq(false), anyCollection(), eq(true), eq(List.of(actorId)), eq(false), eq(false), eq(false),
                any(), any(), eq(false), any(), anyString(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(new LeadQuery(0, 20, null, null, null, false));

        verify(leadRepository).searchV2(eq(tenantId), eq(""), eq(""), anyCollection(), eq(false), anyCollection(),
                eq(false), anyCollection(), eq(true), eq(List.of(actorId)), eq(false), eq(false), eq(false),
                any(), any(), eq(false), any(), anyString(), any(Pageable.class));
    }

    @Test
    void employeeCannotFilterUnassignedLeads() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        stubContext(tenantId, actorId);
        when(membershipLookup.activeRole(actorId, tenantId)).thenReturn(Optional.of("EMPLOYEE"));

        assertThatThrownBy(() -> service.list(new LeadQuery(0, 20, null, null, null, true)))
                .isInstanceOf(AppException.class);
        verify(leadRepository, never()).searchV2(any(), any(), any(), anyCollection(), anyBoolean(), anyCollection(),
                anyBoolean(), anyCollection(), anyBoolean(), anyCollection(), anyBoolean(), anyBoolean(),
                anyBoolean(), any(), any(), anyBoolean(), any(), anyString(), any());
    }

    private void stubContext(UUID tenantId, UUID actorId) {
        when(currentContext.requireActiveTenantId()).thenReturn(tenantId);
        when(currentContext.requireUserId()).thenReturn(actorId);
    }

    private PipelineEntity pipeline(UUID tenantId, UUID pipelineId) {
        return new PipelineEntity(pipelineId, tenantId, "Sales", "ACTIVE", clock.instant(), clock.instant());
    }

    private PipelineStageEntity stage(UUID tenantId, UUID pipelineId, UUID stageId) {
        return new PipelineStageEntity(stageId, tenantId, pipelineId, "New", 1, false, null,
                clock.instant(), clock.instant());
    }

    private LeadEntity existingLead(UUID tenantId, UUID leadId) {
        return new LeadEntity(leadId, tenantId, UUID.randomUUID(), UUID.randomUUID(), null, "Existing lead",
                null, null, null, null, "INR", null, "ACTIVE", UUID.randomUUID(),
                clock.instant(), clock.instant(), null);
    }
}
