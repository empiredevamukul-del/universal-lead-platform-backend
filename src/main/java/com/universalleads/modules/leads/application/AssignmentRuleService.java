package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.dto.AssignmentRuleRequest;
import com.universalleads.modules.leads.api.dto.AssignmentRuleResponse;
import com.universalleads.modules.leads.api.dto.ReorderAssignmentRulesRequest;
import com.universalleads.modules.leads.api.dto.TestAssignmentRequest;
import com.universalleads.modules.leads.api.dto.TestAssignmentResponse;
import com.universalleads.modules.leads.domain.AssignmentRuleEntity;
import com.universalleads.modules.leads.domain.AssignmentRuleMemberEntity;
import com.universalleads.modules.leads.domain.CampaignEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.infrastructure.AssignmentRuleMemberRepository;
import com.universalleads.modules.leads.infrastructure.AssignmentRuleRepository;
import com.universalleads.modules.leads.infrastructure.CampaignRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AssignmentRuleService {

    private final AssignmentRuleRepository ruleRepository;
    private final AssignmentRuleMemberRepository memberRepository;
    private final LeadSourceRepository sourceRepository;
    private final CampaignRepository campaignRepository;
    private final MembershipLookup membershipLookup;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final AssignmentService assignmentService;
    private final Clock clock;

    public AssignmentRuleService(AssignmentRuleRepository ruleRepository,
                                 AssignmentRuleMemberRepository memberRepository,
                                 LeadSourceRepository sourceRepository,
                                 CampaignRepository campaignRepository,
                                 MembershipLookup membershipLookup,
                                 AuthorizationService authorizationService,
                                 CurrentContext currentContext,
                                 AuditService auditService,
                                 AssignmentService assignmentService,
                                 Clock clock) {
        this.ruleRepository = ruleRepository;
        this.memberRepository = memberRepository;
        this.sourceRepository = sourceRepository;
        this.campaignRepository = campaignRepository;
        this.membershipLookup = membershipLookup;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.assignmentService = assignmentService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AssignmentRuleResponse> listRules() {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        return ruleRepository.findByTenantIdOrderByPriorityAscCreatedAtAsc(tenantId).stream()
                .map(rule -> toResponse(tenantId, rule))
                .toList();
    }

    @Transactional
    public AssignmentRuleResponse createRule(AssignmentRuleRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        validateConditions(tenantId, request);
        validatePool(tenantId, request);
        boolean defaultRule = Boolean.TRUE.equals(request.defaultRule());
        if (defaultRule && ruleRepository.findByTenantIdAndDefaultRuleTrue(tenantId).isPresent()) {
            throw AppException.conflict("DEFAULT_RULE_EXISTS", "This workspace already has a default assignment rule.");
        }
        Instant now = clock.instant();
        int priority = request.priority() != null ? request.priority() : nextPriority(tenantId);
        AssignmentRuleEntity rule = ruleRepository.save(new AssignmentRuleEntity(
                UUID.randomUUID(), tenantId, request.name().trim(), priority, defaultRule,
                !Boolean.FALSE.equals(request.active()), request.sourceId(), request.campaignId(),
                Boolean.TRUE.equals(request.requireCheckedIn()), Boolean.TRUE.equals(request.withinWorkingHours()),
                request.maxUntouched(), !Boolean.FALSE.equals(request.skipOnLeave()),
                request.fallbackMode() == null ? "UNASSIGNED" : request.fallbackMode(),
                "MANAGER".equals(request.fallbackMode()) ? request.fallbackUserId() : null,
                null, now, now));
        replaceMembers(tenantId, rule.getId(), request.members(), now);
        auditService.record(tenantId, actorId, "ASSIGNMENT_RULE_CREATED", "ASSIGNMENT_RULE", rule.getId(),
                null, Map.of("name", rule.getName(), "priority", priority, "defaultRule", defaultRule), null);
        return toResponse(tenantId, rule);
    }

    @Transactional
    public AssignmentRuleResponse updateRule(UUID ruleId, AssignmentRuleRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        AssignmentRuleEntity rule = ruleRepository.findByIdAndTenantId(ruleId, tenantId)
                .orElseThrow(() -> AppException.notFound("ASSIGNMENT_RULE_NOT_FOUND", "Assignment rule is not available in this workspace."));
        validateConditions(tenantId, request);
        validatePool(tenantId, request);
        boolean defaultRule = Boolean.TRUE.equals(request.defaultRule());
        if (defaultRule) {
            ruleRepository.findByTenantIdAndDefaultRuleTrue(tenantId).ifPresent(other -> {
                if (!other.getId().equals(ruleId)) {
                    throw AppException.conflict("DEFAULT_RULE_EXISTS", "This workspace already has a default assignment rule.");
                }
            });
        }
        Map<String, Object> before = Map.of("name", rule.getName(), "priority", rule.getPriority(),
                "active", rule.isActive());
        int priority = request.priority() != null ? request.priority() : rule.getPriority();
        rule.update(request.name().trim(), priority, defaultRule,
                !Boolean.FALSE.equals(request.active()), request.sourceId(), request.campaignId(),
                Boolean.TRUE.equals(request.requireCheckedIn()), Boolean.TRUE.equals(request.withinWorkingHours()),
                request.maxUntouched(), !Boolean.FALSE.equals(request.skipOnLeave()),
                request.fallbackMode() == null ? "UNASSIGNED" : request.fallbackMode(),
                "MANAGER".equals(request.fallbackMode()) ? request.fallbackUserId() : null,
                clock.instant());
        ruleRepository.save(rule);
        if (request.members() != null) {
            replaceMembers(tenantId, rule.getId(), request.members(), clock.instant());
        }
        auditService.record(tenantId, actorId, "ASSIGNMENT_RULE_UPDATED", "ASSIGNMENT_RULE", rule.getId(),
                before, Map.of("name", rule.getName(), "priority", priority, "active", rule.isActive()), null);
        return toResponse(tenantId, rule);
    }

    @Transactional
    public List<AssignmentRuleResponse> reorderRules(ReorderAssignmentRulesRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        Set<UUID> seen = new HashSet<>();
        int position = 10;
        for (UUID ruleId : request.orderedRuleIds()) {
            AssignmentRuleEntity rule = ruleRepository.findByIdAndTenantId(ruleId, tenantId)
                    .orElseThrow(() -> AppException.notFound("ASSIGNMENT_RULE_NOT_FOUND", "Assignment rule is not available in this workspace."));
            if (!seen.add(ruleId)) {
                throw AppException.badRequest("DUPLICATE_RULE_ID", "Each rule may appear only once when reordering.");
            }
            rule.setPriority(position, clock.instant());
            position += 10;
            ruleRepository.save(rule);
        }
        auditService.record(tenantId, actorId, "ASSIGNMENT_RULES_REORDERED", "ASSIGNMENT_RULE", null,
                null, Map.of("count", seen.size()), null);
        return listRulesInternal(tenantId);
    }

    @Transactional(readOnly = true)
    public TestAssignmentResponse testRule(TestAssignmentRequest request) {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        if (request.sourceId() != null) {
            sourceRepository.findByIdAndTenantId(request.sourceId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("SOURCE_NOT_FOUND", "Lead source is not available in this workspace."));
        }
        if (request.campaignId() != null) {
            campaignRepository.findByIdAndTenantId(request.campaignId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("CAMPAIGN_NOT_FOUND", "Campaign is not available in this workspace."));
        }
        return assignmentService.testAssign(tenantId, request.sourceId(), request.campaignId());
    }

    private List<AssignmentRuleResponse> listRulesInternal(UUID tenantId) {
        return ruleRepository.findByTenantIdOrderByPriorityAscCreatedAtAsc(tenantId).stream()
                .map(rule -> toResponse(tenantId, rule))
                .toList();
    }

    private void validateConditions(UUID tenantId, AssignmentRuleRequest request) {
        if (request.sourceId() != null) {
            sourceRepository.findByIdAndTenantId(request.sourceId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("SOURCE_NOT_FOUND", "Lead source is not available in this workspace."));
        }
        if (request.campaignId() != null) {
            CampaignEntity campaign = campaignRepository.findByIdAndTenantId(request.campaignId(), tenantId)
                    .orElseThrow(() -> AppException.notFound("CAMPAIGN_NOT_FOUND", "Campaign is not available in this workspace."));
            if (request.sourceId() != null && !campaign.getSourceId().equals(request.sourceId())) {
                throw AppException.unprocessable("CAMPAIGN_SOURCE_MISMATCH", "The campaign does not belong to the selected source.");
            }
        }
        if ("MANAGER".equals(request.fallbackMode())) {
            if (request.fallbackUserId() == null) {
                throw AppException.badRequest("FALLBACK_USER_REQUIRED", "Select a fallback manager.");
            }
            if (!membershipLookup.isActiveMember(request.fallbackUserId(), tenantId)) {
                throw AppException.unprocessable("FALLBACK_NOT_A_MEMBER", "The fallback manager is not an active member of this workspace.");
            }
        }
    }

    private void validatePool(UUID tenantId, AssignmentRuleRequest request) {
        if (request.members() == null) {
            return;
        }
        Set<UUID> seen = new HashSet<>();
        for (AssignmentRuleRequest.MemberInput member : request.members()) {
            if (member.userId() == null || !seen.add(member.userId())) {
                throw AppException.badRequest("DUPLICATE_POOL_MEMBER", "Each employee may appear only once in a pool.");
            }
            if (!membershipLookup.isActiveMember(member.userId(), tenantId)) {
                throw AppException.unprocessable("POOL_MEMBER_NOT_A_MEMBER", "A pool member is not an active member of this workspace.");
            }
        }
    }

    private void replaceMembers(UUID tenantId, UUID ruleId, List<AssignmentRuleRequest.MemberInput> members, Instant now) {
        memberRepository.deleteByTenantIdAndRuleId(tenantId, ruleId);
        if (members == null) {
            return;
        }
        int position = 1;
        for (AssignmentRuleRequest.MemberInput member : members) {
            int weight = member.weight() == null ? 1 : Math.max(1, Math.min(10, member.weight()));
            memberRepository.save(new AssignmentRuleMemberEntity(
                    UUID.randomUUID(), tenantId, ruleId, member.userId(), position++, weight, true, now));
        }
    }

    private int nextPriority(UUID tenantId) {
        List<AssignmentRuleEntity> rules =
                ruleRepository.findByTenantIdOrderByPriorityAscCreatedAtAsc(tenantId);
        if (rules == null || rules.isEmpty()) {
            return 10;
        }
        return rules.stream().mapToInt(AssignmentRuleEntity::getPriority).max().orElse(0) + 10;
    }

    private AssignmentRuleResponse toResponse(UUID tenantId, AssignmentRuleEntity rule) {
        String sourceName = rule.getSourceId() == null ? null
                : sourceRepository.findById(rule.getSourceId()).map(LeadSourceEntity::getName).orElse(null);
        String campaignName = rule.getCampaignId() == null ? null
                : campaignRepository.findById(rule.getCampaignId()).map(CampaignEntity::getName).orElse(null);
        String fallbackName = rule.getFallbackUserId() == null ? null
                : membershipLookup.memberInfo(rule.getFallbackUserId(), tenantId)
                        .map(info -> info.fullName()).orElse(null);
        List<AssignmentRuleResponse.Member> members = memberRepository
                .findByTenantIdAndRuleIdOrderByPositionAsc(tenantId, rule.getId()).stream()
                .map(member -> new AssignmentRuleResponse.Member(member.getUserId(),
                        membershipLookup.memberInfo(member.getUserId(), tenantId)
                                .map(info -> info.fullName()).orElse(null),
                        member.getPosition(), member.getWeight(), member.isActive()))
                .toList();
        return new AssignmentRuleResponse(rule.getId(), rule.getName(), rule.getPriority(), rule.isDefaultRule(),
                rule.isActive(), rule.getSourceId(), sourceName, rule.getCampaignId(), campaignName,
                rule.isRequireCheckedIn(), rule.isWithinWorkingHours(), rule.getMaxUntouched(),
                rule.isSkipOnLeave(), rule.getFallbackMode(), rule.getFallbackUserId(), fallbackName,
                rule.getLastUserId(), members);
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }
}
