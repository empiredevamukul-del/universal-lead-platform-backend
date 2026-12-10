package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.dto.CampaignResponse;
import com.universalleads.modules.leads.api.dto.CreateCampaignRequest;
import com.universalleads.modules.leads.api.dto.CreateSourceRequest;
import com.universalleads.modules.leads.api.dto.SourceResponse;
import com.universalleads.modules.leads.api.dto.UpdateSourceRequest;
import com.universalleads.modules.leads.domain.CampaignEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.infrastructure.CampaignRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class SourceCampaignService {

    private final LeadSourceRepository sourceRepository;
    private final CampaignRepository campaignRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final Clock clock;

    public SourceCampaignService(LeadSourceRepository sourceRepository,
                                 CampaignRepository campaignRepository,
                                 AuthorizationService authorizationService,
                                 CurrentContext currentContext,
                                 AuditService auditService,
                                 Clock clock) {
        this.sourceRepository = sourceRepository;
        this.campaignRepository = campaignRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SourceResponse> listSources() {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        return sourceRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .map(SourceResponse::from)
                .toList();
    }

    @Transactional
    public SourceResponse createSource(CreateSourceRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        String name = request.name().trim();
        if (sourceRepository.existsByTenantIdAndNameIgnoreCase(tenantId, name)) {
            throw AppException.conflict("SOURCE_NAME_EXISTS", "A lead source with this name already exists.");
        }
        var now = clock.instant();
        LeadSourceEntity source = sourceRepository.save(new LeadSourceEntity(
                UUID.randomUUID(), tenantId, name, nullableText(request.icon()), true, false, now, now));
        auditService.record(tenantId, actorId, "LEAD_SOURCE_CREATED", "LEAD_SOURCE", source.getId(),
                null, Map.of("name", name), null);
        return SourceResponse.from(source);
    }

    @Transactional
    public SourceResponse updateSource(UUID sourceId, UpdateSourceRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        LeadSourceEntity source = sourceRepository.findByIdAndTenantId(sourceId, tenantId)
                .orElseThrow(() -> AppException.notFound("SOURCE_NOT_FOUND", "Lead source is not available in this workspace."));
        String name = request.name() == null || request.name().isBlank() ? source.getName() : request.name().trim();
        if (sourceRepository.existsByTenantIdAndNameIgnoreCaseAndIdNot(tenantId, name, sourceId)) {
            throw AppException.conflict("SOURCE_NAME_EXISTS", "A lead source with this name already exists.");
        }
        boolean active = request.active() == null ? source.isActive() : request.active();
        String icon = request.icon() == null ? source.getIcon() : nullableText(request.icon());
        Map<String, Object> before = Map.of("name", source.getName(), "active", source.isActive());
        source.update(name, icon, active, clock.instant());
        sourceRepository.save(source);
        auditService.record(tenantId, actorId, "LEAD_SOURCE_UPDATED", "LEAD_SOURCE", source.getId(),
                before, Map.of("name", name, "active", active), null);
        return SourceResponse.from(source);
    }

    @Transactional(readOnly = true)
    public List<CampaignResponse> listCampaigns(UUID sourceId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        List<CampaignEntity> campaigns = sourceId == null
                ? campaignRepository.findByTenantIdOrderByNameAsc(tenantId)
                : campaignRepository.findByTenantIdAndSourceIdOrderByNameAsc(tenantId, sourceId);
        return campaigns.stream().map(campaign -> CampaignResponse.from(campaign,
                sourceRepository.findById(campaign.getSourceId()).map(LeadSourceEntity::getName).orElse(null))).toList();
    }

    @Transactional
    public CampaignResponse createCampaign(CreateCampaignRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        LeadSourceEntity source = activeSource(tenantId, request.sourceId());
        CampaignEntity campaign = getOrCreateCampaign(tenantId, source.getId(), request.name().trim(),
                nullableText(request.externalId()));
        auditService.record(tenantId, actorId, "CAMPAIGN_CREATED", "CAMPAIGN", campaign.getId(),
                null, Map.of("name", campaign.getName()), null);
        return CampaignResponse.from(campaign, source.getName());
    }

    public LeadSourceEntity activeSource(UUID tenantId, UUID sourceId) {
        LeadSourceEntity source = sourceRepository.findByIdAndTenantId(sourceId, tenantId)
                .orElseThrow(() -> AppException.notFound("SOURCE_NOT_FOUND", "Lead source is not available in this workspace."));
        if (!source.isActive()) {
            throw AppException.unprocessable("SOURCE_INACTIVE", "Inactive lead sources cannot be used for new leads.");
        }
        return source;
    }

    public Optional<LeadSourceEntity> findSourceByName(UUID tenantId, String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return sourceRepository.findByTenantIdAndNameIgnoreCase(tenantId, name.trim());
    }

    public LeadSourceEntity getOrCreateSource(UUID tenantId, String name) {
        return findSourceByName(tenantId, name).orElseGet(() -> {
            var now = clock.instant();
            return sourceRepository.save(new LeadSourceEntity(
                    UUID.randomUUID(), tenantId, name.trim(), null, true, false, now, now));
        });
    }

    public CampaignEntity getOrCreateCampaign(UUID tenantId, UUID sourceId, String name, String externalId) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return campaignRepository.findByTenantIdAndSourceIdAndNameIgnoreCase(tenantId, sourceId, name.trim())
                .orElseGet(() -> {
                    var now = clock.instant();
                    return campaignRepository.save(new CampaignEntity(
                            UUID.randomUUID(), tenantId, sourceId, name.trim(),
                            externalId == null || externalId.isBlank() ? null : externalId.trim(),
                            true, now, now));
                });
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static String nullableText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
