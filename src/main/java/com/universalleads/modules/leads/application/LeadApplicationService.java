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
import com.universalleads.modules.leads.api.dto.AddNoteRequest;
import com.universalleads.modules.leads.api.dto.AssignLeadRequest;
import com.universalleads.modules.leads.api.dto.BulkActionResponse;
import com.universalleads.modules.leads.api.dto.BulkAssignRequest;
import com.universalleads.modules.leads.api.dto.BulkDeleteRequest;
import com.universalleads.modules.leads.api.dto.BulkFollowupRequest;
import com.universalleads.modules.leads.api.dto.BulkStatusRequest;
import com.universalleads.modules.leads.api.dto.ChangeStageRequest;
import com.universalleads.modules.leads.api.dto.CreateLeadRequest;
import com.universalleads.modules.leads.api.dto.LeadActivityResponse;
import com.universalleads.modules.leads.api.dto.LeadCountsResponse;
import com.universalleads.modules.leads.api.dto.LeadDetailResponse;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.api.dto.ScheduleFollowupRequest;
import com.universalleads.modules.leads.api.dto.UpdateLeadRequest;
import com.universalleads.modules.leads.domain.CampaignEntity;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.capartners.infrastructure.CaPartnerRepository;
import com.universalleads.modules.clients.domain.ClientEntity;
import com.universalleads.modules.clients.infrastructure.ClientRepository;
import com.universalleads.modules.leads.api.event.LeadAutomationEvents;
import org.springframework.context.ApplicationEventPublisher;
import com.universalleads.modules.followups.domain.FollowUpEntity;
import com.universalleads.modules.followups.infrastructure.FollowUpRepository;
import com.universalleads.modules.leads.infrastructure.CampaignRepository;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LeadApplicationService implements LeadService {

    private static final String ACTIVE = "ACTIVE";
    static final UUID NIL_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final Set<String> SORTS = Set.of(
            "createdDesc", "createdAsc", "nameAsc", "nameDesc", "statusAsc", "statusDesc");
    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");

    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final LeadSourceRepository sourceRepository;
    private final CampaignRepository campaignRepository;
    private final MembershipLookup membershipLookup;
    private final LeadAccessPolicy leadAccessPolicy;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final AssignmentService assignmentService;
    private final SourceCampaignService sourceCampaignService;
    private final FollowUpRepository followUpRepository;
    private final ClientRepository clientRepository;
    private final CaPartnerRepository caPartnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public LeadApplicationService(LeadRepository leadRepository,
                                  LeadActivityRepository activityRepository,
                                  PipelineRepository pipelineRepository,
                                  PipelineStageRepository stageRepository,
                                  LeadSourceRepository sourceRepository,
                                  CampaignRepository campaignRepository,
                                  MembershipLookup membershipLookup,
                                  LeadAccessPolicy leadAccessPolicy,
                                  AuthorizationService authorizationService,
                                  CurrentContext currentContext,
                                  AuditService auditService,
                                  AssignmentService assignmentService,
                                  SourceCampaignService sourceCampaignService,
                                  FollowUpRepository followUpRepository,
                                  ClientRepository clientRepository,
                                  CaPartnerRepository caPartnerRepository,
                                  ApplicationEventPublisher eventPublisher,
                                  Clock clock) {
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.sourceRepository = sourceRepository;
        this.campaignRepository = campaignRepository;
        this.membershipLookup = membershipLookup;
        this.leadAccessPolicy = leadAccessPolicy;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.assignmentService = assignmentService;
        this.sourceCampaignService = sourceCampaignService;
        this.followUpRepository = followUpRepository;
        this.clientRepository = clientRepository;
        this.caPartnerRepository = caPartnerRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    private record ResolvedFilters(
            String search, String phoneSuffix, List<UUID> stageIds,
            boolean sourceFilterActive, List<UUID> sourceIds,
            boolean campaignFilterActive, List<UUID> campaignIds,
            boolean ownerFilterActive, List<UUID> ownerIds, boolean includeUnassignedOwner,
            boolean unassignedOnly, boolean untouchedOnly,
            Instant dateFrom, Instant dateTo, boolean importBatchFilterActive, UUID importBatchId, String sort) {
    }

    private record NameMaps(Map<UUID, PipelineStageEntity> stages, Map<UUID, String> sources,
                            Map<UUID, String> campaigns, Map<UUID, String> members) {
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<LeadResponse> list(LeadQuery query) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        leadAccessPolicy.requireFilterAllowed(actorId, tenantId, query, true);
        int page = Math.max(query.page(), 0);
        int size = query.size() < 1 ? 20 : Math.min(query.size(), 100);
        ResolvedFilters filters = resolve(tenantId, actorId, query, true);
        Page<LeadEntity> results = leadRepository.searchV2(
                tenantId, filters.search(), filters.phoneSuffix(), filters.stageIds(),
                filters.sourceFilterActive(), filters.sourceIds(),
                filters.campaignFilterActive(), filters.campaignIds(),
                filters.ownerFilterActive(), filters.ownerIds(), filters.includeUnassignedOwner(),
                filters.unassignedOnly(), filters.untouchedOnly(),
                filters.dateFrom(), filters.dateTo(), filters.importBatchFilterActive(), filters.importBatchId(), filters.sort(),
                PageRequest.of(page, size));
        NameMaps maps = buildMaps(tenantId, results.getContent());
        return new PagedResponse<>(
                results.getContent().stream().map(lead -> toResponse(lead, maps)).toList(),
                results.getNumber(), results.getSize(), results.getTotalElements(), results.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public LeadCountsResponse counts(LeadQuery query) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        leadAccessPolicy.requireFilterAllowed(actorId, tenantId, query, false);
        ResolvedFilters filters = resolve(tenantId, actorId, query, false);
        List<Object[]> countRows = leadRepository.countsV2(
                tenantId, filters.search(), filters.phoneSuffix(), filters.stageIds(),
                filters.sourceFilterActive(), filters.sourceIds(),
                filters.campaignFilterActive(), filters.campaignIds(),
                filters.ownerFilterActive(), filters.ownerIds(), filters.includeUnassignedOwner(),
                filters.dateFrom(), filters.dateTo(), filters.importBatchFilterActive(), filters.importBatchId());
        Object[] row = countRows == null || countRows.isEmpty() ? null : countRows.get(0);
        long unassigned = row == null || row.length < 1 || row[0] == null ? 0L : ((Number) row[0]).longValue();
        long untouched = row == null || row.length < 2 || row[1] == null ? 0L : ((Number) row[1]).longValue();
        return new LeadCountsResponse(unassigned, untouched);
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
        LeadResponse response = toResponse(lead);
        return new LeadDetailResponse(response, pipeline.getName(), stage.getName(),
                activitiesFor(tenantId, leadId), response.sourceName(), response.campaignName());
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
        boolean employee = leadAccessPolicy.isEmployee(actorId, tenantId);
        PipelineEntity pipeline = activePipeline(tenantId, request.pipelineId());
        PipelineStageEntity stage = stageInPipeline(tenantId, pipeline.getId(), request.stageId());

        String phone = normalizePhone(request.phone(), request.phone() != null && !request.phone().isBlank());
        String email = normalizeEmail(request.email());
        if (phone == null && email == null) {
            throw AppException.badRequest("CONTACT_REQUIRED", "At least one of Email or Phone must be filled.");
        }

        UUID sourceId = null;
        if (request.sourceId() != null) {
            LeadSourceEntity source = sourceCampaignService.activeSource(tenantId, request.sourceId());
            sourceId = source != null ? source.getId() : request.sourceId();
        }
        UUID campaignId = null;
        if (request.campaignId() != null) {
            CampaignEntity campaign = campaignRepository.findByIdAndTenantId(request.campaignId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("CAMPAIGN_NOT_FOUND", "Campaign is not available in this workspace."));
            if (sourceId != null && !campaign.getSourceId().equals(sourceId)) {
                throw AppException.unprocessable("CAMPAIGN_SOURCE_MISMATCH", "The campaign does not belong to the selected source.");
            }
            campaignId = campaign.getId();
            if (sourceId == null) {
                sourceId = campaign.getSourceId();
            }
        }

        if (!Boolean.TRUE.equals(request.forceCreate())) {
            findDuplicate(tenantId, phone, email).ifPresent(existing -> {
                throw new DuplicateLeadException(existing.getId(), existing.getName(), existing.getOwnerId());
            });
        }

        Instant now = clock.instant();
        if (request.nextFollowupAt() != null && request.nextFollowupAt().isBefore(now)) {
            throw AppException.badRequest("FOLLOWUP_IN_PAST", "Next follow-up date cannot be in the past.");
        }
        String priority = normalizePriority(request.priority());

        UUID ownerId;
        if (request.ownerId() != null) {
            if (!request.ownerId().equals(actorId)) {
                authorizationService.requirePermission(actorId, tenantId, Permission.LEAD_ASSIGN);
                ensureActiveMember(tenantId, request.ownerId());
            }
            ownerId = request.ownerId();
        } else if (employee) {
            ownerId = actorId;
        } else {
            ownerId = null;
        }

        BigDecimal budgetMin = request.budgetMin();
        BigDecimal budgetMax = request.budgetMax();
        ensureValidBudget(budgetMin, budgetMax);
        String name = request.name().trim();
        String currency = normalizeCurrency(request.currency(), "INR");
        LeadEntity lead = new LeadEntity(
                UUID.randomUUID(), tenantId, pipeline.getId(), stage.getId(), ownerId, name,
                phone, email, budgetMin, budgetMax, currency,
                nullableText(request.preferredLocation()), ACTIVE, actorId, now, now, null);
        lead.updateBranding(nullableText(request.company()), sourceId, campaignId, priority,
                nullableText(request.site()), request.nextFollowupAt(), now);
        if (request.referredByPartnerId() != null) {
            caPartnerRepository.findByIdAndTenantId(request.referredByPartnerId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("CA_PARTNER_NOT_FOUND", "CA partner is not available in this workspace."));
            lead.setReferredByPartnerId(request.referredByPartnerId());
        }
        if (request.formAnswers() != null && !request.formAnswers().isEmpty()) {
            lead.setImportContext(null, null, request.formAnswers());
        }
        if (ownerId != null) {
            lead.changeOwner(ownerId, now);
        }
        leadRepository.save(lead);
        if (ownerId == null && !employee) {
            assignmentService.tryAssign(tenantId, lead, actorId);
        }
        recordActivity(tenantId, actorId, lead, "LEAD_CREATED", null, Map.of(), lead.snapshot());
        eventPublisher.publishEvent(new LeadAutomationEvents.LeadCreated(tenantId, lead.getId(), actorId));
        Map<String, Object> after = new HashMap<>();
        after.put("name", name);
        if (sourceId != null) {
            after.put("sourceId", sourceId.toString());
        }
        auditService.record(tenantId, actorId, "LEAD_CREATED", "LEAD", lead.getId(),
                null, after, correlationOrNull());
        return toResponse(lead);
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
        String phone = request.phone() == null ? lead.getPhone()
                : request.phone().isBlank() ? null : normalizePhone(request.phone(), true);
        String email = request.email() == null ? lead.getEmail()
                : request.email().isBlank() ? null : normalizeEmail(request.email());
        if (phone == null && email == null) {
            throw AppException.badRequest("CONTACT_REQUIRED", "At least one of Email or Phone must be filled.");
        }
        lead.updateDetails(name, phone, email, budgetMin, budgetMax, currency,
                request.preferredLocation() == null ? lead.getPreferredLocation() : nullableText(request.preferredLocation()),
                clock.instant());

        UUID sourceId = lead.getSourceId();
        if (request.sourceId() != null) {
            LeadSourceEntity source = sourceCampaignService.activeSource(tenantId, request.sourceId());
            sourceId = source != null ? source.getId() : request.sourceId();
        }
        UUID campaignId = lead.getCampaignId();
        if (request.campaignId() != null) {
            CampaignEntity campaign = campaignRepository.findByIdAndTenantId(request.campaignId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("CAMPAIGN_NOT_FOUND", "Campaign is not available in this workspace."));
            if (sourceId != null && !campaign.getSourceId().equals(sourceId)) {
                throw AppException.unprocessable("CAMPAIGN_SOURCE_MISMATCH", "The campaign does not belong to the selected source.");
            }
            campaignId = campaign.getId();
        }
        String priority = request.priority() == null ? lead.getPriority() : normalizePriority(request.priority());
        String company = request.company() == null ? lead.getCompany() : nullableText(request.company());
        String site = request.site() == null ? lead.getSite() : nullableText(request.site());
        Instant nextFollowup = request.nextFollowupAt() == null ? lead.getNextFollowupAt() : request.nextFollowupAt();
        lead.updateBranding(company, sourceId, campaignId, priority, site, nextFollowup, clock.instant());
        if (request.referredByPartnerId() != null) {
            caPartnerRepository.findByIdAndTenantId(request.referredByPartnerId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("CA_PARTNER_NOT_FOUND", "CA partner is not available in this workspace."));
            lead.setReferredByPartnerId(request.referredByPartnerId());
        }
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_UPDATED", null, before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_UPDATED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse changeStage(UUID leadId, ChangeStageRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        PipelineStageEntity target = stageInPipeline(tenantId, lead.getPipelineId(), request.stageId());
        PipelineStageEntity current = stageRepository
                .findByIdAndTenantIdAndPipelineId(lead.getStageId(), tenantId, lead.getPipelineId())
                .orElse(null);
        if (current != null && "CONVERTED".equals(current.getStageType())
                && !target.getId().equals(current.getId())) {
            throw AppException.unprocessable("CONVERTED_READONLY", "A converted lead's status cannot be changed.");
        }
        String lostReason = request.lostReason() == null ? null : request.lostReason().trim();
        if ("LOST".equals(target.getStageType()) && (lostReason == null || lostReason.isBlank())) {
            throw AppException.badRequest("LOST_REASON_REQUIRED", "A reason is required when moving a lead to Lost.");
        }
        Map<String, Object> before = lead.snapshot();
        Instant now = clock.instant();
        lead.changeStage(target.getId(), now);
        lead.applyStageOutcome(target.getStageType(), lostReason, now);
        leadRepository.save(lead);
        if ("CONVERTED".equals(target.getStageType())) {
            ensureClientForLead(tenantId, lead, now);
        }
        recordActivity(tenantId, actorId, lead, "LEAD_STAGE_CHANGED",
                "Status changed from " + (current == null ? "previous status" : current.getName())
                        + " to " + target.getName(), before, lead.snapshot());
        eventPublisher.publishEvent(new LeadAutomationEvents.LeadStatusChanged(tenantId, lead.getId(), actorId,
                current == null ? null : current.getName(), target.getName()));
        auditService.record(tenantId, actorId, "LEAD_STAGE_CHANGED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse assign(UUID leadId, AssignLeadRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_ASSIGN);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        return assignInternal(tenantId, actorId, lead, request.ownerId(), null);
    }

    @Override
    @Transactional
    public LeadResponse scheduleFollowup(UUID leadId, ScheduleFollowupRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        Instant now = clock.instant();
        if (request.followUpAt().isBefore(now)) {
            throw AppException.badRequest("FOLLOWUP_IN_PAST", "Follow-up date cannot be in the past.");
        }
        lead.scheduleFollowup(request.followUpAt(), nullableText(request.note()), now);
        leadRepository.save(lead);
        FollowUpEntity createdFollowUp = insertFollowUpRecord(tenantId, actorId, lead, request.followUpAt(), nullableText(request.note()), now);
        Map<String, Object> after = new HashMap<>();
        after.put("followUpAt", request.followUpAt().toString());
        String message = "Follow-up scheduled for " + request.followUpAt();
        after.put("message", message);
        recordActivity(tenantId, actorId, lead, "FOLLOWUP_SCHEDULED", message, Map.of(), after);
        eventPublisher.publishEvent(new LeadAutomationEvents.FollowUpCreated(tenantId, lead.getId(), createdFollowUp.getId(), actorId));
        auditService.record(tenantId, actorId, "LEAD_FOLLOWUP_SCHEDULED", "LEAD", lead.getId(),
                null, Map.of("followUpAt", request.followUpAt().toString()), correlationOrNull());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse addNote(UUID leadId, AddNoteRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        String text = request.text().trim();
        Instant now = clock.instant();
        lead.touchActivity(now);
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "LEAD_NOTE", text, Map.of(),
                Map.of("message", text, "note", text));
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse logCall(UUID leadId) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, leadId);
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        Instant now = clock.instant();
        lead.touchActivity(now);
        leadRepository.save(lead);
        recordActivity(tenantId, actorId, lead, "CALL_LOGGED", "Call logged", Map.of(),
                Map.of("message", "Call logged"));
        return toResponse(lead);
    }

    @Override
    @Transactional
    public BulkActionResponse bulkAssign(BulkAssignRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_ASSIGN);
        UUID actorId = currentContext.requireUserId();
        List<UUID> pool = request.roundRobinUserIds() == null ? List.of() : request.roundRobinUserIds();
        if (!pool.isEmpty()) {
            for (UUID userId : pool) {
                ensureActiveMember(tenantId, userId);
            }
        } else if (request.ownerId() == null) {
            throw AppException.badRequest("ASSIGNEE_REQUIRED", "Select an employee or a round-robin pool.");
        } else {
            ensureActiveMember(tenantId, request.ownerId());
        }
        int succeeded = 0;
        int failed = 0;
        int poolIndex = 0;
        for (UUID leadId : request.leadIds()) {
            try {
                LeadEntity lead = activeLead(tenantId, leadId);
                UUID target = pool.isEmpty() ? request.ownerId() : pool.get(poolIndex++ % pool.size());
                assignInternal(tenantId, actorId, lead, target, "Bulk assignment");
                succeeded++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        auditService.record(tenantId, actorId, "LEADS_BULK_ASSIGNED", "LEAD", null, null,
                Map.of("requested", request.leadIds().size(), "succeeded", succeeded, "failed", failed),
                correlationOrNull());
        return new BulkActionResponse(request.leadIds().size(), succeeded, 0, failed);
    }

    @Override
    @Transactional
    public BulkActionResponse bulkStatus(BulkStatusRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        PipelineStageEntity targetMeta = stageRepository.findByIdAndTenantId(request.stageId(), tenantId)
                .orElseThrow(() -> AppException.notFound("STAGE_NOT_FOUND", "Stage is not available in this workspace."));
        String lostReason = request.lostReason() == null ? null : request.lostReason().trim();
        if ("LOST".equals(targetMeta.getStageType()) && (lostReason == null || lostReason.isBlank())) {
            throw AppException.badRequest("LOST_REASON_REQUIRED", "A reason is required when moving leads to Lost.");
        }
        int succeeded = 0;
        int skipped = 0;
        int failed = 0;
        for (UUID leadId : request.leadIds()) {
            try {
                LeadEntity lead = activeLead(tenantId, leadId);
                leadAccessPolicy.requireVisible(actorId, tenantId, lead);
                PipelineStageEntity current = stageRepository
                        .findByIdAndTenantIdAndPipelineId(lead.getStageId(), tenantId, lead.getPipelineId())
                        .orElse(null);
                if (current != null && "CONVERTED".equals(current.getStageType())) {
                    skipped++;
                    continue;
                }
                PipelineStageEntity target = stageInPipeline(tenantId, lead.getPipelineId(), request.stageId());
                Instant now = clock.instant();
                lead.changeStage(target.getId(), now);
                lead.applyStageOutcome(target.getStageType(), lostReason, now);
                leadRepository.save(lead);
                if ("CONVERTED".equals(target.getStageType())) {
                    ensureClientForLead(tenantId, lead, now);
                }
                recordActivity(tenantId, actorId, lead, "LEAD_STAGE_CHANGED",
                        "Status changed from " + (current == null ? "previous status" : current.getName())
                                + " to " + target.getName(), Map.of(), lead.snapshot());
                eventPublisher.publishEvent(new LeadAutomationEvents.LeadStatusChanged(tenantId, lead.getId(), actorId,
                        current == null ? null : current.getName(), target.getName()));
                succeeded++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        return new BulkActionResponse(request.leadIds().size(), succeeded, skipped, failed);
    }

    @Override
    @Transactional
    public BulkActionResponse bulkFollowup(BulkFollowupRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        Instant now = clock.instant();
        if (request.followUpAt().isBefore(now)) {
            throw AppException.badRequest("FOLLOWUP_IN_PAST", "Follow-up date cannot be in the past.");
        }
        int succeeded = 0;
        int failed = 0;
        for (UUID leadId : request.leadIds()) {
            try {
                LeadEntity lead = activeLead(tenantId, leadId);
                leadAccessPolicy.requireVisible(actorId, tenantId, lead);
                lead.scheduleFollowup(request.followUpAt(), nullableText(request.note()), now);
                leadRepository.save(lead);
                FollowUpEntity createdFollowUp = insertFollowUpRecord(tenantId, actorId, lead, request.followUpAt(), nullableText(request.note()), now);
                Map<String, Object> after = new HashMap<>();
                after.put("followUpAt", request.followUpAt().toString());
                recordActivity(tenantId, actorId, lead, "FOLLOWUP_SCHEDULED",
                        "Follow-up scheduled for " + request.followUpAt(), Map.of(), after);
                eventPublisher.publishEvent(new LeadAutomationEvents.FollowUpCreated(tenantId, lead.getId(), createdFollowUp.getId(), actorId));
                succeeded++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        return new BulkActionResponse(request.leadIds().size(), succeeded, 0, failed);
    }

    @Override
    @Transactional
    public BulkActionResponse bulkDelete(BulkDeleteRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_DELETE);
        UUID actorId = currentContext.requireUserId();
        int succeeded = 0;
        int failed = 0;
        for (UUID leadId : request.leadIds()) {
            try {
                LeadEntity lead = activeLead(tenantId, leadId);
                Map<String, Object> before = lead.snapshot();
                lead.softDelete(clock.instant());
                leadRepository.save(lead);
                recordActivity(tenantId, actorId, lead, "LEAD_DELETED", null, before, lead.snapshot());
                succeeded++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        auditService.record(tenantId, actorId, "LEADS_BULK_DELETED", "LEAD", null, null,
                Map.of("requested", request.leadIds().size(), "succeeded", succeeded, "failed", failed),
                correlationOrNull());
        return new BulkActionResponse(request.leadIds().size(), succeeded, 0, failed);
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
        recordActivity(tenantId, actorId, lead, "LEAD_DELETED", null, before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_DELETED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
    }

    private LeadResponse assignInternal(UUID tenantId, UUID actorId, LeadEntity lead, UUID ownerId, String context) {
        if (ownerId != null) {
            ensureActiveMember(tenantId, ownerId);
        }
        Map<String, Object> before = lead.snapshot();
        lead.changeOwner(ownerId, clock.instant());
        leadRepository.save(lead);
        String message = ownerId == null ? "Lead unassigned" : "Lead assigned";
        if (context != null) {
            message = context;
        }
        recordActivity(tenantId, actorId, lead, "LEAD_ASSIGNED", message, before, lead.snapshot());
        auditService.record(tenantId, actorId, "LEAD_ASSIGNED", "LEAD", lead.getId(),
                before, lead.snapshot(), correlationOrNull());
        return toResponse(lead);
    }

    private ResolvedFilters resolve(UUID tenantId, UUID actorId, LeadQuery query, boolean applyTab) {
        boolean employee = leadAccessPolicy.isEmployee(actorId, tenantId);
        List<PipelineStageEntity> allStages = safeList(stageRepository.findByTenantId(tenantId));
        Set<UUID> allowedStages = allStages.stream().map(PipelineStageEntity::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<UUID> requestedStages = query.stageIds() == null ? List.of() : query.stageIds();
        if (!requestedStages.isEmpty()) {
            allowedStages.retainAll(new LinkedHashSet<>(requestedStages));
        }
        String tab = query.tab() == null ? "all" : query.tab().toLowerCase(Locale.ROOT);
        if (applyTab && ("converted".equals(tab) || "lost".equals(tab))) {
            String type = "converted".equals(tab) ? "CONVERTED" : "LOST";
            Set<UUID> typeStages = allStages.stream()
                    .filter(stage -> type.equals(stage.getStageType()))
                    .map(PipelineStageEntity::getId)
                    .collect(Collectors.toSet());
            allowedStages.retainAll(typeStages);
        }
        List<UUID> stageIds = allowedStages.isEmpty() ? List.of(NIL_UUID) : List.copyOf(allowedStages);

        List<UUID> sourceIds = query.sourceIds() == null ? List.of() : query.sourceIds();
        List<UUID> campaignIds = query.campaignIds() == null ? List.of() : query.campaignIds();

        boolean ownerFilterActive;
        List<UUID> ownerIds;
        boolean includeUnassigned = false;
        boolean unassignedOnly = false;
        if (employee) {
            ownerFilterActive = true;
            ownerIds = List.of(actorId);
        } else if (applyTab && "unassigned".equals(tab)) {
            ownerFilterActive = false;
            ownerIds = List.of(NIL_UUID);
            unassignedOnly = true;
        } else {
            List<UUID> assignees = query.assigneeIds() == null ? List.of() : query.assigneeIds();
            includeUnassigned = query.includeUnassignedOwner();
            ownerFilterActive = !assignees.isEmpty() || includeUnassigned;
            ownerIds = assignees.isEmpty() ? List.of(NIL_UUID) : assignees;
        }

        String search = query.search() == null || query.search().isBlank() ? "" : query.search().trim();
        String phoneSuffix = PhoneNormalizer.searchSuffix(search); if (phoneSuffix == null) { phoneSuffix = ""; }
        String sort = query.sort() != null && SORTS.contains(query.sort()) ? query.sort() : "createdDesc";
        return new ResolvedFilters(search, phoneSuffix, stageIds,
                !sourceIds.isEmpty(), sourceIds.isEmpty() ? List.of(NIL_UUID) : sourceIds,
                !campaignIds.isEmpty(), campaignIds.isEmpty() ? List.of(NIL_UUID) : campaignIds,
                ownerFilterActive, ownerIds, includeUnassigned,
                unassignedOnly, applyTab && "untouched".equals(tab),
                query.dateFrom() == null ? Instant.EPOCH : query.dateFrom(), query.dateTo() == null ? Instant.parse("9999-12-31T23:59:59Z") : query.dateTo(), query.importBatchId() != null, query.importBatchId() == null ? NIL_UUID : query.importBatchId(), sort);
    }

    Optional<LeadEntity> findDuplicate(UUID tenantId, String phone, String email) {
        if (phone != null) {
            Optional<LeadEntity> byPhone = leadRepository.findByTenantIdAndStatusAndPhone(tenantId, ACTIVE, phone);
            if (byPhone.isPresent()) {
                return byPhone;
            }
        }
        if (email != null) {
            return leadRepository.findByTenantIdAndStatusAndEmailIgnoreCase(tenantId, ACTIVE, email);
        }
        return Optional.empty();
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

    /** Repo method used by bulk status validation across pipelines. */
    private PipelineStageEntity stageInTenant(UUID tenantId, UUID stageId) {
        return stageRepository.findByIdAndTenantId(stageId, tenantId)
                .orElseThrow(() -> AppException.notFound("STAGE_NOT_FOUND", "Stage is not available in this workspace."));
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

    private static String normalizePhone(String value, boolean required) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return PhoneNormalizer.normalize(value)
                .orElseThrow(() -> AppException.badRequest("INVALID_PHONE", "Enter a valid mobile number."));
    }

    private static String normalizeEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String email = PhoneNormalizer.normalizeEmail(value);
        if (!PhoneNormalizer.isValidEmail(email)) {
            throw AppException.badRequest("INVALID_EMAIL", "Enter a valid email address.");
        }
        return email;
    }

    private static String normalizePriority(String value) {
        if (value == null || value.isBlank()) {
            return "MEDIUM";
        }
        String priority = value.trim().toUpperCase(Locale.ROOT);
        if (!PRIORITIES.contains(priority)) {
            throw AppException.badRequest("INVALID_PRIORITY", "Priority must be Low, Medium or High.");
        }
        return priority;
    }

    private static String nullableText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private FollowUpEntity insertFollowUpRecord(UUID tenantId, UUID actorId, LeadEntity lead, Instant at, String note, Instant now) {
        String subject = note == null || note.isBlank() ? "Call with " + lead.getName() : note;
        return followUpRepository.save(new FollowUpEntity(UUID.randomUUID(), tenantId, lead.getId(), subject, "Call",
                lead.getOwnerId(), at, FollowUpEntity.STATUS_PENDING, note, actorId, null, now, now));
    }

    private void ensureClientForLead(UUID tenantId, LeadEntity lead, Instant now) {
        if (clientRepository.existsByTenantIdAndLeadId(tenantId, lead.getId())) {
            return;
        }
        String service = null;
        Object serviceValue = lead.getFormAnswers() == null ? null : lead.getFormAnswers().get("Services Interested");
        if (serviceValue != null && !String.valueOf(serviceValue).isBlank()) {
            service = String.valueOf(serviceValue);
        }
        Instant convertedAt = lead.getConvertedAt() == null ? now : lead.getConvertedAt();
        clientRepository.save(new ClientEntity(UUID.randomUUID(), tenantId, lead.getId(), lead.getName(),
                lead.getEmail(), lead.getPhone(), lead.getCompany(), service, lead.getOwnerId(), "ACTIVE",
                convertedAt, now, now));
    }

    private void recordActivity(UUID tenantId, UUID actorId, LeadEntity lead, String action,
                                String message, Map<String, Object> before, Map<String, Object> after) {
        Map<String, Object> afterWithMessage = new HashMap<>(after == null ? Map.of() : after);
        if (message != null) {
            afterWithMessage.putIfAbsent("message", message);
        }
        activityRepository.save(new LeadActivityEntity(
                UUID.randomUUID(), tenantId, lead.getId(), actorId, action,
                before == null ? Map.of() : before, afterWithMessage, message, correlationOrNull(), clock.instant()));
    }

    private List<LeadActivityResponse> activitiesFor(UUID tenantId, UUID leadId) {
        return activityRepository.findByTenantIdAndLeadIdOrderByCreatedAtDesc(tenantId, leadId).stream()
                .map(activity -> new LeadActivityResponse(
                        activity.getId(), activity.getLeadId(), activity.getActorUserId(), activity.getAction(),
                        activity.getBeforeData(), activity.getAfterData(), activity.getCreatedAt(), activity.getMessage()))
                .toList();
    }

    private NameMaps buildMaps(UUID tenantId, List<LeadEntity> leads) {
        Map<UUID, PipelineStageEntity> stages = safeList(stageRepository.findByTenantId(tenantId)).stream()
                .collect(Collectors.toMap(PipelineStageEntity::getId, stage -> stage, (a, b) -> a));
        Map<UUID, String> sources = safeList(sourceRepository.findByTenantIdOrderByNameAsc(tenantId)).stream()
                .collect(Collectors.toMap(LeadSourceEntity::getId, LeadSourceEntity::getName, (a, b) -> a));
        Map<UUID, String> campaigns = safeList(campaignRepository.findByTenantIdOrderByNameAsc(tenantId)).stream()
                .collect(Collectors.toMap(CampaignEntity::getId, CampaignEntity::getName, (a, b) -> a));
        List<MembershipLookup.MemberInfo> members = membershipLookup.activeMembers(tenantId);
        Map<UUID, String> memberNames = members == null ? Map.of() : members.stream()
                .collect(Collectors.toMap(MembershipLookup.MemberInfo::userId,
                        MembershipLookup.MemberInfo::fullName, (a, b) -> a));
        return new NameMaps(stages, sources, campaigns, memberNames);
    }

    private LeadResponse toResponse(LeadEntity lead, NameMaps maps) {
        PipelineStageEntity stage = maps.stages().get(lead.getStageId());
        return buildResponse(lead,
                stage == null ? null : stage.getName(),
                stage == null ? null : stage.getStageType(),
                lead.getSourceId() == null ? null : maps.sources().get(lead.getSourceId()),
                lead.getCampaignId() == null ? null : maps.campaigns().get(lead.getCampaignId()),
                lead.getOwnerId() == null ? null : maps.members().get(lead.getOwnerId()));
    }

    private LeadResponse toResponse(LeadEntity lead) {
        PipelineStageEntity stage = stageRepository
                .findByIdAndTenantIdAndPipelineId(lead.getStageId(), lead.getTenantId(), lead.getPipelineId())
                .orElse(null);
        String sourceName = lead.getSourceId() == null ? null
                : sourceRepository.findByIdAndTenantId(lead.getSourceId(), lead.getTenantId())
                        .map(LeadSourceEntity::getName).orElse(null);
        String campaignName = lead.getCampaignId() == null ? null
                : campaignRepository.findByIdAndTenantId(lead.getCampaignId(), lead.getTenantId())
                        .map(CampaignEntity::getName).orElse(null);
        String ownerName = lead.getOwnerId() == null ? null
                : membershipLookup.memberInfo(lead.getOwnerId(), lead.getTenantId())
                        .map(MembershipLookup.MemberInfo::fullName).orElse(null);
        return buildResponse(lead, stage == null ? null : stage.getName(),
                stage == null ? null : stage.getStageType(), sourceName, campaignName, ownerName);
    }

    private LeadResponse buildResponse(LeadEntity lead, String stageName, String stageType,
                                       String sourceName, String campaignName, String ownerName) {
        return new LeadResponse(
                lead.getId(), lead.getTenantId(), lead.getPipelineId(), lead.getStageId(), lead.getOwnerId(),
                lead.getName(), lead.getPhone(), lead.getEmail(), lead.getBudgetMin(), lead.getBudgetMax(),
                lead.getCurrency(), lead.getPreferredLocation(), lead.getStatus(), lead.getCreatedAt(), lead.getUpdatedAt(),
                lead.getCompany(), lead.getSourceId(), sourceName, lead.getCampaignId(), campaignName,
                lead.getExternalRef(), lead.getFormAnswers(), lead.getPriority(), lead.getAssignedAt(),
                lead.getAssignmentRuleId(), lead.getNextFollowupAt(), lead.getFollowUpNote(), lead.getLastActivityAt(),
                lead.getConvertedAt(), lead.getLostReason(), lead.getImportBatchId(), lead.getSite(),
                stageName, stageType, ownerName, lead.getReferredByPartnerId());
    }

    private static <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }

    private UUID correlationOrNull() {
        try {
            return UUID.fromString(com.universalleads.common.security.CorrelationContext.get());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
