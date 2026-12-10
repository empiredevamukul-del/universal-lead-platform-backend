package com.universalleads.modules.leads.application;

import com.universalleads.common.security.CorrelationContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.MembershipLookup.MemberInfo;
import com.universalleads.modules.leads.api.dto.TestAssignmentResponse;
import com.universalleads.modules.leads.domain.AssignmentRuleEntity;
import com.universalleads.modules.leads.domain.AssignmentRuleMemberEntity;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.AssignmentRuleMemberRepository;
import com.universalleads.modules.leads.infrastructure.AssignmentRuleRepository;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Round-robin assignment per BRD Section 5. The rule row is locked with a
 * pessimistic write lock so two simultaneous leads never receive the same turn
 * (FR-53), and the pointer stores the last assignee's user ID (FR-54), which
 * keeps the rotation correct when the pool changes.
 */
@Service
public class AssignmentService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    public record Result(boolean assigned, UUID userId, UUID ruleId, String ruleName, String reason) {
        static Result unassigned(String reason) {
            return new Result(false, null, null, null, reason);
        }
    }

    private final AssignmentRuleRepository ruleRepository;
    private final AssignmentRuleMemberRepository memberRepository;
    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final MembershipLookup membershipLookup;
    private final AuditService auditService;
    private final Clock clock;

    public AssignmentService(AssignmentRuleRepository ruleRepository,
                             AssignmentRuleMemberRepository memberRepository,
                             LeadRepository leadRepository,
                             LeadActivityRepository activityRepository,
                             MembershipLookup membershipLookup,
                             AuditService auditService,
                             Clock clock) {
        this.ruleRepository = ruleRepository;
        this.memberRepository = memberRepository;
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.membershipLookup = membershipLookup;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public Result tryAssign(UUID tenantId, LeadEntity lead, UUID actorId) {
        if (lead.getOwnerId() != null) {
            return new Result(true, lead.getOwnerId(), lead.getAssignmentRuleId(), null, "ALREADY_ASSIGNED");
        }
        AssignmentRuleEntity rule = matchingRule(tenantId, lead.getSourceId(), lead.getCampaignId());
        if (rule == null) {
            return Result.unassigned("NO_RULE");
        }
        AssignmentRuleEntity locked = ruleRepository.findByIdAndTenantIdForUpdate(rule.getId(), tenantId)
                .orElse(rule);
        List<AssignmentRuleMemberEntity> members = activeMembers(tenantId, locked.getId());
        Instant now = clock.instant();
        MemberInfo chosen = select(locked, members, tenantId, now);
        if (chosen == null) {
            if ("MANAGER".equals(locked.getFallbackMode()) && locked.getFallbackUserId() != null) {
                MemberInfo fallback = membershipLookup.memberInfo(locked.getFallbackUserId(), tenantId)
                        .orElse(null);
                if (fallback != null && fallback.active()) {
                    lead.assignByRule(fallback.userId(), locked.getId(), now);
                    leadRepository.save(lead);
                    String message = "Assigned to fallback manager " + fallback.fullName()
                            + " (no eligible pool member)";
                    recordActivity(tenantId, actorId, lead, "LEAD_ASSIGNED", message,
                            Map.of("ownerId", fallback.userId().toString(),
                                    "ruleId", locked.getId().toString(), "message", message));
                    return new Result(true, fallback.userId(), locked.getId(), locked.getName(), "FALLBACK");
                }
            }
            Map<String, Object> after = new HashMap<>();
            after.put("ruleId", locked.getId().toString());
            after.put("ruleName", locked.getName());
            auditService.record(tenantId, actorId, "ASSIGNMENT_NO_ELIGIBLE", "LEAD", lead.getId(),
                    null, after, correlationOrNull());
            return new Result(false, null, locked.getId(), locked.getName(), "NO_ELIGIBLE");
        }
        lead.assignByRule(chosen.userId(), locked.getId(), now);
        leadRepository.save(lead);
        locked.setLastUserId(chosen.userId(), now);
        ruleRepository.save(locked);
        String message = "Auto-assigned to " + chosen.fullName() + " via rule: " + locked.getName();
        Map<String, Object> after = new HashMap<>();
        after.put("ownerId", chosen.userId().toString());
        after.put("ruleId", locked.getId().toString());
        after.put("ruleName", locked.getName());
        after.put("message", message);
        recordActivity(tenantId, actorId, lead, "LEAD_AUTO_ASSIGNED", message, after);
        return new Result(true, chosen.userId(), locked.getId(), locked.getName(), "ROUND_ROBIN");
    }

    /** Dry-run used by the Assignment Rules Test button (FR-57). Does not move the pointer. */
    @Transactional(readOnly = true)
    public TestAssignmentResponse testAssign(UUID tenantId, UUID sourceId, UUID campaignId) {
        AssignmentRuleEntity rule = matchingRule(tenantId, sourceId, campaignId);
        if (rule == null) {
            return new TestAssignmentResponse(null, null, null, null,
                    "No active rule matches this source/campaign; the lead would stay Unassigned.");
        }
        List<AssignmentRuleMemberEntity> members = activeMembers(tenantId, rule.getId());
        MemberInfo chosen = select(rule, members, tenantId, clock.instant());
        if (chosen != null) {
            return new TestAssignmentResponse(rule.getId(), rule.getName(), chosen.userId(), chosen.fullName(),
                    "Would assign to " + chosen.fullName() + " via rule: " + rule.getName());
        }
        if ("MANAGER".equals(rule.getFallbackMode()) && rule.getFallbackUserId() != null) {
            MemberInfo fallback = membershipLookup.memberInfo(rule.getFallbackUserId(), tenantId).orElse(null);
            if (fallback != null && fallback.active()) {
                return new TestAssignmentResponse(rule.getId(), rule.getName(), fallback.userId(),
                        fallback.fullName(), "No eligible pool member; fallback manager "
                        + fallback.fullName() + " would receive the lead.");
            }
        }
        return new TestAssignmentResponse(rule.getId(), rule.getName(), null, null,
                "Rule " + rule.getName() + " matches, but no pool member is currently eligible; "
                        + "the lead would stay Unassigned.");
    }

    AssignmentRuleEntity matchingRule(UUID tenantId, UUID sourceId, UUID campaignId) {
        List<AssignmentRuleEntity> rules =
                ruleRepository.findByTenantIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(tenantId);
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        for (AssignmentRuleEntity rule : rules) {
            if (!rule.isDefaultRule() && matches(rule, sourceId, campaignId)) {
                return rule;
            }
        }
        for (AssignmentRuleEntity rule : rules) {
            if (rule.isDefaultRule()) {
                return rule;
            }
        }
        return null;
    }

    private boolean matches(AssignmentRuleEntity rule, UUID sourceId, UUID campaignId) {
        if (rule.getSourceId() != null && !rule.getSourceId().equals(sourceId)) {
            return false;
        }
        return rule.getCampaignId() == null || rule.getCampaignId().equals(campaignId);
    }

    private List<AssignmentRuleMemberEntity> activeMembers(UUID tenantId, UUID ruleId) {
        List<AssignmentRuleMemberEntity> members =
                memberRepository.findByTenantIdAndRuleIdOrderByPositionAsc(tenantId, ruleId);
        if (members == null) {
            return List.of();
        }
        return members.stream().filter(AssignmentRuleMemberEntity::isActive).toList();
    }

    MemberInfo select(AssignmentRuleEntity rule, List<AssignmentRuleMemberEntity> members,
                      UUID tenantId, Instant now) {
        List<UUID> sequence = new ArrayList<>();
        for (AssignmentRuleMemberEntity member : members) {
            for (int i = 0; i < Math.max(1, member.getWeight()); i++) {
                sequence.add(member.getUserId());
            }
        }
        if (sequence.isEmpty()) {
            return null;
        }
        int lastIndex = rule.getLastUserId() == null ? -1 : sequence.lastIndexOf(rule.getLastUserId());
        int start = lastIndex >= 0 ? (lastIndex + 1) % sequence.size() : 0;
        for (int offset = 0; offset < sequence.size(); offset++) {
            UUID userId = sequence.get((start + offset) % sequence.size());
            MemberInfo info = membershipLookup.memberInfo(userId, tenantId).orElse(null);
            if (info != null && eligible(info, rule, tenantId, now)) {
                return info;
            }
        }
        return null;
    }

    private boolean eligible(MemberInfo info, AssignmentRuleEntity rule, UUID tenantId, Instant now) {
        if (!info.active()) {
            return false;
        }
        if (rule.isSkipOnLeave() && info.onLeave()) {
            return false;
        }
        if (rule.isRequireCheckedIn() && !info.checkedIn()) {
            return false;
        }
        if (rule.isWithinWorkingHours() && !withinWorkingHours(now)) {
            return false;
        }
        if (rule.getMaxUntouched() != null) {
            long untouched = leadRepository
                    .countByTenantIdAndStatusAndOwnerIdAndLastActivityAtIsNull(
                            tenantId, "ACTIVE", info.userId());
            if (untouched >= rule.getMaxUntouched()) {
                return false;
            }
        }
        return true;
    }

    static boolean withinWorkingHours(Instant instant) {
        ZonedDateTime ist = instant.atZone(IST);
        DayOfWeek day = ist.getDayOfWeek();
        boolean workingDay = day != DayOfWeek.SUNDAY;
        return workingDay && ist.getHour() >= 9 && ist.getHour() < 19;
    }

    private void recordActivity(UUID tenantId, UUID actorId, LeadEntity lead, String action,
                                String message, Map<String, Object> after) {
        activityRepository.save(new LeadActivityEntity(
                UUID.randomUUID(), tenantId, lead.getId(), actorId, action,
                Map.of(), after, message, correlationOrNull(), clock.instant()));
    }

    private UUID correlationOrNull() {
        try {
            return UUID.fromString(CorrelationContext.get());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
