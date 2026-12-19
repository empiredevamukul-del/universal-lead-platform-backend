package com.universalleads.modules.clients.application;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.clients.api.dto.ClientDtos.ClientResponse;
import com.universalleads.modules.clients.api.dto.ClientDtos.CreateClientRequest;
import com.universalleads.modules.clients.domain.ClientEntity;
import com.universalleads.modules.clients.infrastructure.ClientRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import com.universalleads.modules.leads.api.LeadService;
import com.universalleads.modules.leads.api.dto.ChangeStageRequest;
import com.universalleads.modules.leads.application.LeadAccessPolicy;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final UserAccountRepository userRepository;
    private final LeadAccessPolicy leadAccessPolicy;
    private final LeadService leadService;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final Clock clock;

    public ClientService(ClientRepository clientRepository,
                         LeadRepository leadRepository,
                         PipelineStageRepository stageRepository,
                         UserAccountRepository userRepository,
                         LeadAccessPolicy leadAccessPolicy,
                         LeadService leadService,
                         AuthorizationService authorizationService,
                         CurrentContext currentContext,
                         Clock clock) {
        this.clientRepository = clientRepository;
        this.leadRepository = leadRepository;
        this.stageRepository = stageRepository;
        this.userRepository = userRepository;
        this.leadAccessPolicy = leadAccessPolicy;
        this.leadService = leadService;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PagedResponse<ClientResponse> list(int page, int size, String search, List<UUID> assigneeIds) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        boolean employeeOnly = leadAccessPolicy.isEmployee(actorId, tenantId);
        var result = clientRepository.search(tenantId, employeeOnly, actorId,
                assigneeIds != null && !assigneeIds.isEmpty(),
                assigneeIds == null ? List.of() : assigneeIds,
                search == null ? "" : search.trim(),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return PagedResponse.from(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public ClientResponse get(UUID clientId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        ClientEntity client = clientRepository.findByIdAndTenantId(clientId, tenantId)
                .orElseThrow(() -> AppException.notFound("CLIENT_NOT_FOUND", "Client is not available in this workspace."));
        if (leadAccessPolicy.isEmployee(actorId, tenantId) && !actorId.equals(client.getAssignedUserId())) {
            throw AppException.forbidden("CLIENT_ACCESS_DENIED", "Employees can access only clients assigned to them.");
        }
        return toResponse(client);
    }

    @Transactional
    public ClientResponse create(CreateClientRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_CREATE);
        Instant now = clock.instant();
        ClientEntity client = clientRepository.save(new ClientEntity(
                UUID.randomUUID(), tenantId, null, request.name().trim(), trimmed(request.email()),
                trimmed(request.phone()), trimmed(request.company()), trimmed(request.service()),
                request.assignedUserId(), "ACTIVE", now, now, now));
        return toResponse(client);
    }

    /**
     * Convert a lead to a client: moves the lead to its pipeline's Converted stage
     * (via the existing lead service, so activity/audit stay consistent) and ensures
     * exactly one client record exists for the lead. Idempotent.
     */
    @Transactional
    public ClientResponse convertLead(UUID leadId) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = leadRepository.findByIdAndTenantIdAndStatus(leadId, tenantId, "ACTIVE")
                .orElseThrow(() -> AppException.notFound("LEAD_NOT_FOUND", "Lead is not available in this workspace."));
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        var convertedStage = stageRepository.findByTenantIdAndPipelineIdOrderByPositionAsc(tenantId, lead.getPipelineId())
                .stream()
                .filter(stage -> "CONVERTED".equals(stage.getStageType()))
                .findFirst()
                .orElseThrow(() -> AppException.unprocessable("CONVERTED_STAGE_MISSING",
                        "This pipeline has no Converted stage."));
        if (!convertedStage.getId().equals(lead.getStageId())) {
            leadService.changeStage(leadId, new ChangeStageRequest(convertedStage.getId(), null));
            lead = leadRepository.findById(leadId).orElseThrow();
        }
        return toResponse(ensureClientForLead(tenantId, lead, clock.instant()));
    }

    /**
     * Idempotently create the client row for a converted lead. Called by the
     * convert endpoint and by lead stage changes that land on Converted.
     */
    @Transactional
    public ClientEntity ensureClientForLead(UUID tenantId, LeadEntity lead, Instant now) {
        Optional<ClientEntity> existing = clientRepository.findByTenantIdAndLeadId(tenantId, lead.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Instant convertedAt = lead.getConvertedAt() == null ? now : lead.getConvertedAt();
        return clientRepository.save(new ClientEntity(
                UUID.randomUUID(), tenantId, lead.getId(), lead.getName(), lead.getEmail(), lead.getPhone(),
                lead.getCompany(), serviceFromFormAnswers(lead), lead.getOwnerId(), "ACTIVE",
                convertedAt, now, now));
    }

    private String serviceFromFormAnswers(LeadEntity lead) {
        Map<String, Object> answers = lead.getFormAnswers();
        if (answers == null) {
            return null;
        }
        for (String key : List.of("Services Interested", "service", "servicesInterested", "Service")) {
            Object value = answers.get(key);
            if (value != null && !String.valueOf(value).isBlank()) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    private ClientResponse toResponse(ClientEntity client) {
        String assignedName = client.getAssignedUserId() == null ? null
                : userRepository.findById(client.getAssignedUserId()).map(u -> u.getFullName()).orElse(null);
        return new ClientResponse(client.getId(), client.getLeadId(), client.getName(), client.getEmail(),
                client.getPhone(), client.getCompany(), client.getService(), client.getAssignedUserId(),
                assignedName, client.getStatus(), client.getConvertedAt(), client.getCreatedAt());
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
