package com.universalleads.modules.followups.application;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.AssignFollowUpRequest;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.CreateFollowUpRequest;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.FollowUpCountsResponse;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.FollowUpResponse;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.RescheduleFollowUpRequest;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.UpdateFollowUpRequest;
import com.universalleads.modules.followups.domain.FollowUpEntity;
import com.universalleads.modules.followups.infrastructure.FollowUpRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import com.universalleads.modules.leads.api.event.LeadAutomationEvents;
import com.universalleads.modules.leads.application.LeadAccessPolicy;
import org.springframework.context.ApplicationEventPublisher;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class FollowUpService {

    private final FollowUpRepository followUpRepository;
    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final UserAccountRepository userRepository;
    private final LeadAccessPolicy leadAccessPolicy;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public FollowUpService(FollowUpRepository followUpRepository,
                           LeadRepository leadRepository,
                           LeadActivityRepository activityRepository,
                           UserAccountRepository userRepository,
                           LeadAccessPolicy leadAccessPolicy,
                           AuthorizationService authorizationService,
                           CurrentContext currentContext,
                           ApplicationEventPublisher eventPublisher,
                           Clock clock) {
        this.followUpRepository = followUpRepository;
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.userRepository = userRepository;
        this.leadAccessPolicy = leadAccessPolicy;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PagedResponse<FollowUpResponse> list(int page, int size, String search, String status,
                                                String type, List<UUID> assigneeIds,
                                                Instant dateFrom, Instant dateTo) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        boolean employeeOnly = leadAccessPolicy.isEmployee(actorId, tenantId);
        Instant now = clock.instant();
        var result = followUpRepository.search(tenantId, employeeOnly, actorId,
                assigneeIds != null && !assigneeIds.isEmpty(), assigneeIds == null ? List.of() : assigneeIds,
                normalizeStatus(status), now,
                type != null && !type.isBlank(), type == null ? "" : type.trim(),
                fromOrEpoch(dateFrom), toOrMax(dateTo), search == null ? "" : search.trim(),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return PagedResponse.from(result, followUp -> toResponse(followUp, now));
    }

    @Transactional(readOnly = true)
    public FollowUpCountsResponse counts(String search, String type, List<UUID> assigneeIds,
                                         Instant dateFrom, Instant dateTo) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        boolean employeeOnly = leadAccessPolicy.isEmployee(actorId, tenantId);
        Instant now = clock.instant();
        List<UUID> assignees = assigneeIds == null ? List.of() : assigneeIds;
        boolean assigneeActive = !assignees.isEmpty();
        boolean typeActive = type != null && !type.isBlank();
        String typeValue = type == null ? "" : type.trim();
        Instant from = fromOrEpoch(dateFrom);
        Instant to = toOrMax(dateTo);
        String term = search == null ? "" : search.trim();
        long pending = followUpRepository.countFiltered(tenantId, employeeOnly, actorId, assigneeActive,
                assignees, "PENDING", now, typeActive, typeValue, from, to, term);
        long done = followUpRepository.countFiltered(tenantId, employeeOnly, actorId, assigneeActive,
                assignees, "DONE", now, typeActive, typeValue, from, to, term);
        long missed = followUpRepository.countFiltered(tenantId, employeeOnly, actorId, assigneeActive,
                assignees, "MISSED", now, typeActive, typeValue, from, to, term);
        return new FollowUpCountsResponse(pending + done + missed, pending, done, missed);
    }

    @Transactional
    public FollowUpResponse create(CreateFollowUpRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        LeadEntity lead = activeLead(tenantId, request.leadId());
        leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        Instant now = clock.instant();
        if (request.scheduledAt().isBefore(now)) {
            throw AppException.badRequest("FOLLOWUP_IN_PAST", "Follow-up date cannot be in the past.");
        }
        String subject = request.subject() == null || request.subject().isBlank()
                ? "Call with " + lead.getName() : request.subject().trim();
        String type = request.type() == null || request.type().isBlank() ? "Call" : request.type().trim();
        UUID assignee = request.assignedUserId() != null ? request.assignedUserId() : lead.getOwnerId();
        FollowUpEntity followUp = followUpRepository.save(new FollowUpEntity(
                UUID.randomUUID(), tenantId, lead.getId(), subject, type, assignee,
                request.scheduledAt(), FollowUpEntity.STATUS_PENDING, trimmed(request.note()),
                actorId, null, now, now));
        syncLeadNext(tenantId, lead, request.scheduledAt(), trimmed(request.note()), now, true);
        recordLeadActivity(tenantId, actorId, lead, "FOLLOWUP_SCHEDULED",
                "Follow-up scheduled for " + request.scheduledAt(), now);
        eventPublisher.publishEvent(new LeadAutomationEvents.FollowUpCreated(tenantId, lead.getId(), followUp.getId(), actorId));
        return toResponse(followUp, now);
    }

    @Transactional
    public FollowUpResponse complete(UUID followUpId) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        FollowUpEntity followUp = ownedFollowUp(tenantId, actorId, followUpId);
        Instant now = clock.instant();
        Instant wasScheduledAt = followUp.getScheduledAt();
        followUp.complete(now);
        followUpRepository.save(followUp);
        LeadEntity lead = leadRepository.findByIdAndTenantIdAndStatus(
                        followUp.getLeadId(), tenantId, "ACTIVE").orElse(null);
        if (lead != null) {
            if (wasScheduledAt.equals(lead.getNextFollowupAt())) {
                followUpRepository.findFirstByTenantIdAndLeadIdAndStatusOrderByScheduledAtAsc(
                                tenantId, lead.getId(), FollowUpEntity.STATUS_PENDING)
                        .ifPresentOrElse(
                                next -> lead.scheduleFollowup(next.getScheduledAt(), next.getNote(), now),
                                () -> lead.clearNextFollowup(now));
                leadRepository.save(lead);
            }
            recordLeadActivity(tenantId, actorId, lead, "FOLLOWUP_COMPLETED",
                    "Follow-up completed: " + followUp.getSubject(), now);
        }
        return toResponse(followUp, now);
    }

    @Transactional
    public FollowUpResponse reschedule(UUID followUpId, RescheduleFollowUpRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        FollowUpEntity followUp = ownedFollowUp(tenantId, actorId, followUpId);
        Instant now = clock.instant();
        if (request.scheduledAt().isBefore(now)) {
            throw AppException.badRequest("FOLLOWUP_IN_PAST", "Follow-up date cannot be in the past.");
        }
        Instant wasScheduledAt = followUp.getScheduledAt();
        followUp.reschedule(request.scheduledAt(), now);
        followUpRepository.save(followUp);
        LeadEntity lead = leadRepository.findByIdAndTenantIdAndStatus(
                        followUp.getLeadId(), tenantId, "ACTIVE").orElse(null);
        if (lead != null) {
            if (wasScheduledAt.equals(lead.getNextFollowupAt())) {
                lead.scheduleFollowup(request.scheduledAt(), followUp.getNote(), now);
                leadRepository.save(lead);
            }
            recordLeadActivity(tenantId, actorId, lead, "FOLLOWUP_RESCHEDULED",
                    "Follow-up rescheduled to " + request.scheduledAt(), now);
        }
        return toResponse(followUp, now);
    }

    @Transactional
    public FollowUpResponse assign(UUID followUpId, AssignFollowUpRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_ASSIGN);
        UUID actorId = currentContext.requireUserId();
        FollowUpEntity followUp = ownedFollowUp(tenantId, actorId, followUpId);
        Instant now = clock.instant();
        followUp.reassign(request.assignedUserId(), now);
        followUpRepository.save(followUp);
        return toResponse(followUp, now);
    }

    @Transactional
    public FollowUpResponse update(UUID followUpId, UpdateFollowUpRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        FollowUpEntity followUp = ownedFollowUp(tenantId, actorId, followUpId);
        Instant now = clock.instant();
        Instant wasScheduledAt = followUp.getScheduledAt();
        // Rebuild via reschedule semantics: adjust fields through a fresh save-friendly mutation.
        followUp.reschedule(request.scheduledAt(), now);
        // Subject/type/note are immutable in the entity helpers; replace through delete+create is
        // avoided — instead update via the dedicated mutators below.
        followUp.updateDetails(request.subject().trim(), request.type().trim(), trimmed(request.note()), now);
        followUpRepository.save(followUp);
        LeadEntity lead = leadRepository.findByIdAndTenantIdAndStatus(
                        followUp.getLeadId(), tenantId, "ACTIVE").orElse(null);
        if (lead != null && wasScheduledAt.equals(lead.getNextFollowupAt())) {
            lead.scheduleFollowup(request.scheduledAt(), trimmed(request.note()), now);
            leadRepository.save(lead);
        }
        return toResponse(followUp, now);
    }

    private FollowUpEntity ownedFollowUp(UUID tenantId, UUID actorId, UUID followUpId) {
        FollowUpEntity followUp = followUpRepository.findByIdAndTenantId(followUpId, tenantId)
                .orElseThrow(() -> AppException.notFound("FOLLOWUP_NOT_FOUND", "Follow-up is not available in this workspace."));
        LeadEntity lead = leadRepository.findByIdAndTenantIdAndStatus(followUp.getLeadId(), tenantId, "ACTIVE")
                .orElse(null);
        if (lead != null) {
            leadAccessPolicy.requireVisible(actorId, tenantId, lead);
        }
        return followUp;
    }

    private void syncLeadNext(UUID tenantId, LeadEntity lead, Instant scheduledAt, String note,
                              Instant now, boolean onlyIfEarlier) {
        if (lead.getNextFollowupAt() == null || !onlyIfEarlier || scheduledAt.isBefore(lead.getNextFollowupAt())) {
            lead.scheduleFollowup(scheduledAt, note, now);
            leadRepository.save(lead);
        }
    }

    private void recordLeadActivity(UUID tenantId, UUID actorId, LeadEntity lead, String action,
                                    String message, Instant now) {
        activityRepository.save(new LeadActivityEntity(UUID.randomUUID(), tenantId, lead.getId(), actorId,
                action, Map.of(), Map.of("message", message), message, null, now));
    }

    private LeadEntity activeLead(UUID tenantId, UUID leadId) {
        return leadRepository.findByIdAndTenantIdAndStatus(leadId, tenantId, "ACTIVE")
                .orElseThrow(() -> AppException.notFound("LEAD_NOT_FOUND", "Lead is not available in this workspace."));
    }

    private FollowUpResponse toResponse(FollowUpEntity followUp, Instant now) {
        LeadEntity lead = leadRepository.findById(followUp.getLeadId()).orElse(null);
        String assigneeName = followUp.getAssignedUserId() == null ? null
                : userRepository.findById(followUp.getAssignedUserId()).map(u -> u.getFullName()).orElse(null);
        boolean overdue = FollowUpEntity.STATUS_PENDING.equals(followUp.getStatus())
                && followUp.getScheduledAt().isBefore(now);
        String derivedStatus = FollowUpEntity.STATUS_DONE.equals(followUp.getStatus())
                ? "DONE" : overdue ? "MISSED" : "PENDING";
        return new FollowUpResponse(followUp.getId(), followUp.getLeadId(),
                lead == null ? null : lead.getName(),
                lead == null ? null : lead.getEmail(),
                lead == null ? null : lead.getPhone(),
                followUp.getSubject(), followUp.getType(), followUp.getAssignedUserId(), assigneeName,
                followUp.getScheduledAt(), derivedStatus, followUp.getNote(), overdue,
                followUp.getCompletedAt(), followUp.getCreatedAt());
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) return "ALL";
        String value = status.trim().toUpperCase();
        return switch (value) {
            case "PENDING", "DONE", "MISSED" -> value;
            default -> "ALL";
        };
    }

    private static Instant fromOrEpoch(Instant dateFrom) {
        return dateFrom == null ? LocalDate.of(1970, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant() : dateFrom;
    }

    private static Instant toOrMax(Instant dateTo) {
        return dateTo == null ? LocalDate.of(2100, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant() : dateTo;
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
