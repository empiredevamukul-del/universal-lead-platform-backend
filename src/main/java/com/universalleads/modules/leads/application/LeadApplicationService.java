package com.universalleads.modules.leads.application;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.LeadQuery;
import com.universalleads.modules.leads.api.LeadService;
import com.universalleads.modules.leads.api.dto.AssignLeadRequest;
import com.universalleads.modules.leads.api.dto.ChangeStageRequest;
import com.universalleads.modules.leads.api.dto.CreateLeadRequest;
import com.universalleads.modules.leads.api.dto.LeadActivityResponse;
import com.universalleads.modules.leads.api.dto.LeadDetailResponse;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.api.dto.UpdateLeadRequest;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class LeadApplicationService implements LeadService {

    private static final String ACTIVE = "ACTIVE";

    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final MembershipLookup membershipLookup;
    private final LeadAccessPolicy leadAccessPolicy;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final Clock clock;

    public LeadApplicationService(LeadRepository leadRepository,
                                  LeadActivityRepository activityRepository,
                                  PipelineRepository pipelineRepository,
                                  PipelineStageRepository stageRepository,
                                  MembershipLookup membershipLookup,
                                  LeadAccessPolicy leadAccessPolicy,
                                  AuthorizationService authorizationService,
                                  CurrentContext currentContext,
                                  AuditService auditService,
                                  Clock clock) {
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.membershipLookup = membershipLookup;
        this.leadAccessPolicy = leadAccessPolicy;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<LeadResponse> list(LeadQuery query) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        int page = Math.max(query.page(), 0);
        int size = query.size() < 1 ? 20 : Math.min(query.size(), 100);
        String search = query.search() == null || query.search().isBlank() ? null : query.search().trim();
        UUID ownerFilter = leadAccessPolicy.restrictOwnerFilter(
                actorId, tenantId, query.ownerId(), query.unassigned());
        Page<LeadEntity> results = leadRepository.search(
                tenantId, search, query.stageId(), ownerFilter, query.unassigned(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return PagedResponse.from(results, LeadApplicationService::leadResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public LeadDetailResponse get(UUID leadId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        PipelineEntity pipeline = pipelineRepository.findByIdAndTenantId(lead.getPipelineId(), tenantId)
                .orElseThrow(() -> AppException.notFound("PIPELINE_NOT_FOUND", "Pipeline is not available in this workspace."));
        PipelineStageEntity stage = stageRepository
                .findByIdAndTenantIdAndPipelineId(lead.getStageId(), tenantId, lead.getPipelineId())
                .orElseThrow(() -> AppException.notFound("STAGE_NOT_FOUND", "Stage is not available in this pipeline."));
        return new LeadDetailResponse(leadResponse(lead), pipeline.getName(), stage.getName(), activitiesFor(tenantId, leadId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadActivityResponse> activities(UUID leadId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        leadAccessPolicy.requireVisible(actorId, tenantId, activeLead(tenantId, leadId));
        return activitiesFor(tenantId, leadId);
    }

    @Override
    @Transactional
    public LeadResponse create(CreateLeadRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_CREATE);
        UUID actorId = currentContext.requireUserId();
        PipelineEntity pipeline = activePipeline(tenantId, request.pipelineId());
        PipelineStageEntity stage = stageInPipeline(tenantId, pipeline.getId(), request.stageId());
        UUID ownerId = request.ownerId() == null ? actorId : request.ownerId();
        if (!ownerId.equals(actorId)) {
            authorizationService.requirePermission(actorId, tenantId, Permission.LEAD_ASSIGN);
            ensureActiveMember(tenantId, ownerId);
        }
        BigDecimal budgetMin = request.budgetMin();
        BigDecimal budgetMax = request.budgetMax();
        ensureValidBudget(budgetMin, budgetMax);
        String name = request.name().trim();
        String currency = normalizeCurrency(request.currency(), "INR");
        Instant now = clock.instant();
        LeadEntity lead = new LeadEntity(
                UUID.randomUUID(), tenantId, pipeline.getId(), stage.getId(), ownerId, name,
                nullableText(request.phone()), nullableText(request.email()), budgetMin, budgetMax, currency,
                nullableText(request.preferredLocation()), ACTIVE, actorId, now, now, null);
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_CREATED", Map.of(), lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_CREATED", "LEAD", lead.getId(),
                null, Map.of("name", name), correlationOrNull());
        return leadResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse update(UUID leadId, UpdateLeadRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        Map<String, Object> before = lead.snapshot();
        BigDecimal budgetMin = request.budgetMin() == null ? lead.getBudgetMin() : request.budgetMin();
        BigDecimal budgetMax = request.budgetMax() == null ? lead.getBudgetMax() : request.budgetMax();
        ensureValidBudget(budgetMin, budgetMax);
        String name = request.name() == null ? lead.getName() : request.name().trim();
        String currency = request.currency() == null ? lead.getCurrency() : normalizeCurrency(request.currency(), lead.getCurrency());
        lead.updateDetails(
                name,
                request.phone() == null ? lead.getPhone() : nullableText(request.phone()),
                request.email() == null ? lead.getEmail() : nullableText(request.email()),
                budgetMin,
                budgetMax,
                currency,
                request.preferredLocation() == null ? lead.getPreferredLocation() : nullableText(request.preferredLocation()),
                clock.instant());
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_UPDATED", before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_UPDATED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
        return leadResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse changeStage(UUID leadId, ChangeStageRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        PipelineStageEntity stage = stageInPipeline(tenantId, lead.getPipelineId(), request.stageId());
        Map<String, Object> before = lead.snapshot();
        lead.changeStage(stage.getId(), clock.instant());
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_STAGE_CHANGED", before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_STAGE_CHANGED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
        return leadResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse assign(UUID leadId, AssignLeadRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_ASSIGN);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        if (request.ownerId() != null) {
            ensureActiveMember(tenantId, request.ownerId());
        }
        Map<String, Object> before = lead.snapshot();
        lead.changeOwner(request.ownerId(), clock.instant());
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_ASSIGNED", before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_ASSIGNED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
        return leadResponse(lead);
    }

    @Override
    @Transactional
    public void delete(UUID leadId) {
        UUID tenantId = requirePermission(Permission.LEAD_DELETE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        Map<String, Object> before = lead.snapshot();
        lead.softDelete(clock.instant());
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_DELETED", before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_DELETED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private LeadEntity activeLead(UUID tenantId, UUID leadId) {
        return leadRepository.findByIdAndTenantIdAndStatus(leadId, tenantId, ACTIVE)
                .orElseThrow(() -> AppException.notFound("LEAD_NOT_FOUND", "Lead is not available in this workspace."));
    }

    private PipelineEntity activePipeline(UUID tenantId, UUID pipelineId) {
        PipelineEntity pipeline = pipelineRepository.findByIdAndTenantId(pipelineId, tenantId)
                .orElseThrow(() -> AppException.notFound("PIPELINE_NOT_FOUND", "Pipeline is not available in this workspace."));
        if (!ACTIVE.equals(pipeline.getStatus())) {
            throw AppException.unprocessable("PIPELINE_ARCHIVED", "Archived pipelines cannot accept leads.");
        }
        return pipeline;
    }

    private PipelineStageEntity stageInPipeline(UUID tenantId, UUID pipelineId, UUID stageId) {
        return stageRepository.findByIdAndTenantIdAndPipelineId(stageId, tenantId, pipelineId)
                .orElseThrow(() -> AppException.notFound("STAGE_NOT_FOUND", "Stage is not available in this pipeline."));
    }

    private void ensureActiveMember(UUID tenantId, UUID userId) {
        if (!membershipLookup.isActiveMember(userId, tenantId)) {
            throw AppException.unprocessable("OWNER_NOT_A_MEMBER", "The selected owner is not an active member of this workspace.");
        }
    }

    private static void ensureValidBudget(BigDecimal min, BigDecimal max) {
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)) {
            throw AppException.badRequest("INVALID_BUDGET", "Budget values cannot be negative.");
        }
        if (min != null && max != null && max.compareTo(min) < 0) {
            throw AppException.unprocessable("INVALID_BUDGET_RANGE", "Maximum budget cannot be lower than minimum budget.");
        }
    }

    private static String normalizeCurrency(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static String nullableText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private void recordActivity(UUID tenantId, UUID actorId, LeadEntity lead, String action,
                                Map<String, Object> before, Map<String, Object> after) {
        activityRepository.save(new LeadActivityEntity(
                UUID.randomUUID(), tenantId, lead.getId(), actorId, action,
                before, after, correlationOrNull(), clock.instant()));
    }

    private List<LeadActivityResponse> activitiesFor(UUID tenantId, UUID leadId) {
        return activityRepository.findByTenantIdAndLeadIdOrderByCreatedAtDesc(tenantId, leadId).stream()
                .map(activity -> new LeadActivityResponse(
                        activity.getId(), activity.getLeadId(), activity.getActorUserId(), activity.getAction(),
                        activity.getBeforeData(), activity.getAfterData(), activity.getCreatedAt()))
                .toList();
    }

    private UUID correlationOrNull() {
        try {
            return UUID.fromString(com.universalleads.common.security.CorrelationContext.get());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static LeadResponse leadResponse(LeadEntity lead) {
        return new LeadResponse(
                lead.getId(), lead.getTenantId(), lead.getPipelineId(), lead.getStageId(), lead.getOwnerId(),
                lead.getName(), lead.getPhone(), lead.getEmail(), lead.getBudgetMin(), lead.getBudgetMax(),
                lead.getCurrency(), lead.getPreferredLocation(), lead.getStatus(), lead.getCreatedAt(), lead.getUpdatedAt());
    }
}
