package com.universalleads.modules.capartners.application;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.CaCommissionResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.CaPartnerCountsResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.CaPartnerResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.ReferredLeadResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.UpsertCaCommissionRequest;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.UpsertCaPartnerRequest;
import com.universalleads.modules.capartners.domain.CaCommissionEntity;
import com.universalleads.modules.capartners.domain.CaPartnerEntity;
import com.universalleads.modules.capartners.infrastructure.CaCommissionRepository;
import com.universalleads.modules.capartners.infrastructure.CaPartnerRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class CaPartnerService {

    private static final Set<String> STATUSES = Set.of("ACTIVE", "PROSPECT", "INACTIVE");

    private final CaPartnerRepository partnerRepository;
    private final CaCommissionRepository commissionRepository;
    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final UserAccountRepository userRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final Clock clock;

    public CaPartnerService(CaPartnerRepository partnerRepository,
                            CaCommissionRepository commissionRepository,
                            LeadRepository leadRepository,
                            PipelineStageRepository stageRepository,
                            UserAccountRepository userRepository,
                            AuthorizationService authorizationService,
                            CurrentContext currentContext,
                            Clock clock) {
        this.partnerRepository = partnerRepository;
        this.commissionRepository = commissionRepository;
        this.leadRepository = leadRepository;
        this.stageRepository = stageRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PagedResponse<CaPartnerResponse> list(int page, int size, String search, String city, String status) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        var result = partnerRepository.search(tenantId, search == null ? "" : search.trim(),
                city != null && !city.isBlank(), city == null ? "" : city.trim(),
                status != null && !status.isBlank(), status == null ? "" : normalizeStatus(status),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return PagedResponse.from(result, partner -> toResponse(tenantId, partner));
    }

    @Transactional(readOnly = true)
    public CaPartnerCountsResponse counts() {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        long active = 0;
        long prospect = 0;
        long inactive = 0;
        long all = 0;
        for (var row : partnerRepository.countByStatus(tenantId)) {
            all += row.getC();
            if ("ACTIVE".equals(row.getStatus())) active = row.getC();
            if ("PROSPECT".equals(row.getStatus())) prospect = row.getC();
            if ("INACTIVE".equals(row.getStatus())) inactive = row.getC();
        }
        return new CaPartnerCountsResponse(all, active, prospect, inactive);
    }

    @Transactional(readOnly = true)
    public List<String> cities() {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        return partnerRepository.findCities(tenantId);
    }

    @Transactional(readOnly = true)
    public CaPartnerResponse get(UUID id) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        return toResponse(tenantId, owned(tenantId, id));
    }

    @Transactional
    public CaPartnerResponse create(UpsertCaPartnerRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_CREATE);
        var now = clock.instant();
        CaPartnerEntity partner = partnerRepository.save(new CaPartnerEntity(
                UUID.randomUUID(), tenantId, request.name().trim(), trimmed(request.firmName()),
                trimmed(request.email()), trimmed(request.phone()), trimmed(request.city()),
                trimmed(request.specialization()), trimmed(request.icaiNumber()),
                normalizeStatusOrDefault(request.status()), trimmed(request.notes()), now, now));
        return toResponse(tenantId, partner);
    }

    @Transactional
    public CaPartnerResponse update(UUID id, UpsertCaPartnerRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        CaPartnerEntity partner = owned(tenantId, id);
        partner.update(request.name().trim(), trimmed(request.firmName()), trimmed(request.email()),
                trimmed(request.phone()), trimmed(request.city()), trimmed(request.specialization()),
                trimmed(request.icaiNumber()), normalizeStatusOrDefault(request.status()),
                trimmed(request.notes()), clock.instant());
        partnerRepository.save(partner);
        return toResponse(tenantId, partner);
    }

    @Transactional(readOnly = true)
    public List<ReferredLeadResponse> referredLeads(UUID partnerId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        owned(tenantId, partnerId);
        return leadRepository.findByTenantIdAndReferredByPartnerIdOrderByCreatedAtDesc(tenantId, partnerId)
                .stream()
                .map(lead -> {
                    var stage = stageRepository.findByIdAndTenantIdAndPipelineId(
                            lead.getStageId(), tenantId, lead.getPipelineId()).orElse(null);
                    String ownerName = lead.getOwnerId() == null ? null
                            : userRepository.findById(lead.getOwnerId()).map(u -> u.getFullName()).orElse(null);
                    return new ReferredLeadResponse(lead.getId(), lead.getName(), lead.getEmail(), lead.getPhone(),
                            lead.getCompany(), stage == null ? null : stage.getName(),
                            stage == null ? null : stage.getStageType(), ownerName, lead.getCreatedAt());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CaCommissionResponse> commissions(UUID partnerId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        owned(tenantId, partnerId);
        return commissionRepository.findByTenantIdAndPartnerIdOrderByEntryDateDesc(tenantId, partnerId)
                .stream().map(CaPartnerService::toCommissionResponse).toList();
    }

    @Transactional
    public CaCommissionResponse createCommission(UUID partnerId, UpsertCaCommissionRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        owned(tenantId, partnerId);
        var now = clock.instant();
        CaCommissionEntity commission = commissionRepository.save(new CaCommissionEntity(
                UUID.randomUUID(), tenantId, partnerId, request.leadId(), request.clientName().trim(),
                request.entryDate(), request.amount(), normalizeCommissionStatus(request.status()),
                trimmed(request.remark()), now, now));
        return toCommissionResponse(commission);
    }

    @Transactional
    public CaCommissionResponse updateCommission(UUID commissionId, UpsertCaCommissionRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        CaCommissionEntity commission = commissionRepository.findByIdAndTenantId(commissionId, tenantId)
                .orElseThrow(() -> AppException.notFound("COMMISSION_NOT_FOUND", "Commission entry is not available."));
        commission.update(request.leadId(), request.clientName().trim(), request.entryDate(), request.amount(),
                normalizeCommissionStatus(request.status()), trimmed(request.remark()), clock.instant());
        commissionRepository.save(commission);
        return toCommissionResponse(commission);
    }

    @Transactional
    public void deleteCommission(UUID commissionId) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        CaCommissionEntity commission = commissionRepository.findByIdAndTenantId(commissionId, tenantId)
                .orElseThrow(() -> AppException.notFound("COMMISSION_NOT_FOUND", "Commission entry is not available."));
        commissionRepository.delete(commission);
    }

    private CaPartnerResponse toResponse(UUID tenantId, CaPartnerEntity partner) {
        long leadsReferred = leadRepository.countByTenantIdAndReferredByPartnerId(tenantId, partner.getId());
        long clientsConverted = leadRepository.countConvertedByPartner(tenantId, partner.getId());
        BigDecimal earned = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        for (var commission : commissionRepository.findByTenantIdAndPartnerIdOrderByEntryDateDesc(tenantId, partner.getId())) {
            earned = earned.add(commission.getAmount());
            if ("PAID".equals(commission.getStatus())) {
                paid = paid.add(commission.getAmount());
            } else {
                pending = pending.add(commission.getAmount());
            }
        }
        return new CaPartnerResponse(partner.getId(), partner.getName(), partner.getFirmName(), partner.getEmail(),
                partner.getPhone(), partner.getCity(), partner.getSpecialization(), partner.getIcaiNumber(),
                partner.getStatus(), partner.getNotes(), leadsReferred, clientsConverted, earned, pending, paid,
                partner.getCreatedAt(), partner.getUpdatedAt());
    }

    private static CaCommissionResponse toCommissionResponse(CaCommissionEntity c) {
        return new CaCommissionResponse(c.getId(), c.getPartnerId(), c.getLeadId(), c.getClientName(),
                c.getEntryDate(), c.getAmount(), c.getStatus(), c.getRemark(), c.getCreatedAt(), c.getUpdatedAt());
    }

    private CaPartnerEntity owned(UUID tenantId, UUID id) {
        return partnerRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("PARTNER_NOT_FOUND", "Partner is not available in this workspace."));
    }

    private static String normalizeStatus(String status) {
        String value = status.trim().toUpperCase();
        if (!STATUSES.contains(value)) {
            throw AppException.badRequest("INVALID_STATUS", "Status must be Active, Prospect or Inactive.");
        }
        return value;
    }

    private static String normalizeStatusOrDefault(String status) {
        return status == null || status.isBlank() ? "ACTIVE" : normalizeStatus(status);
    }

    private static String normalizeCommissionStatus(String status) {
        if (status == null || status.isBlank()) return "PENDING";
        String value = status.trim().toUpperCase();
        if (!"PENDING".equals(value) && !"PAID".equals(value)) {
            throw AppException.badRequest("INVALID_STATUS", "Commission status must be Pending or Paid.");
        }
        return value;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
