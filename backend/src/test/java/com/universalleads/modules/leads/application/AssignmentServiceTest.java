package com.universalleads.modules.leads.application;

import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.MembershipLookup.MemberInfo;
import com.universalleads.modules.leads.domain.AssignmentRuleEntity;
import com.universalleads.modules.leads.domain.AssignmentRuleMemberEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.AssignmentRuleMemberRepository;
import com.universalleads.modules.leads.infrastructure.AssignmentRuleRepository;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    @Mock
    private AssignmentRuleRepository ruleRepository;
    @Mock
    private AssignmentRuleMemberRepository memberRepository;
    @Mock
    private LeadRepository leadRepository;
    @Mock
    private LeadActivityRepository activityRepository;
    @Mock
    private MembershipLookup membershipLookup;
    @Mock
    private AuditService auditService;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T04:30:00Z"), ZoneOffset.UTC);
    private final UUID tenantId = UUID.randomUUID();
    private final UUID sairaj = UUID.randomUUID();
    private final UUID mukul = UUID.randomUUID();
    private final UUID devashish = UUID.randomUUID();
    private final UUID manager = UUID.randomUUID();

    private AssignmentService service;
    private AssignmentRuleEntity rule;

    @BeforeEach
    void setUp() {
        service = new AssignmentService(ruleRepository, memberRepository, leadRepository,
                activityRepository, membershipLookup, auditService, clock);
        rule = new AssignmentRuleEntity(UUID.randomUUID(), tenantId, "Ofin global", 10, true, true,
                null, null, false, false, null, true, "UNASSIGNED", null, null,
                clock.instant(), clock.instant());
        when(ruleRepository.findByTenantIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(tenantId))
                .thenReturn(List.of(rule));
        when(ruleRepository.findByIdAndTenantIdForUpdate(rule.getId(), tenantId))
                .thenReturn(Optional.of(rule));
        org.mockito.Mockito.lenient().when(leadRepository.save(any(LeadEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        stubMember(sairaj, "Sairaj khandagale", false, true);
        stubMember(mukul, "mukul", false, true);
        stubMember(devashish, "Devashish shahakar", false, true);
        stubMember(manager, "Manager", false, true);
    }

    private void stubMember(UUID userId, String name, boolean onLeave, boolean checkedIn) {
        org.mockito.Mockito.lenient().when(membershipLookup.memberInfo(userId, tenantId))
                .thenReturn(Optional.of(new MemberInfo(userId, name, name + "@company.com",
                        "EMPLOYEE", true, onLeave, checkedIn)));
    }

    private void pool(UUID... userIds) {
        List<AssignmentRuleMemberEntity> members = new java.util.ArrayList<>();
        int position = 1;
        for (UUID userId : userIds) {
            members.add(new AssignmentRuleMemberEntity(UUID.randomUUID(), tenantId, rule.getId(),
                    userId, position++, 1, true, clock.instant()));
        }
        when(memberRepository.findByTenantIdAndRuleIdOrderByPositionAsc(tenantId, rule.getId()))
                .thenReturn(members);
    }

    private LeadEntity unassignedLead() {
        return new LeadEntity(UUID.randomUUID(), tenantId, UUID.randomUUID(), UUID.randomUUID(), null,
                "New lead", "+919594070129", null, null, null, "INR", null, "ACTIVE",
                sairaj, clock.instant(), clock.instant(), null);
    }

    @Test
    void rotatesInPoolOrderAndWrapsAround() {
        pool(sairaj, mukul, devashish);

        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(sairaj);
        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(mukul);
        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(devashish);
        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(sairaj);
        assertThat(rule.getLastUserId()).isEqualTo(sairaj);
    }

    @Test
    void skipsMemberOnLeaveAndResumesWhenBack() {
        pool(sairaj, mukul, devashish);
        stubMember(mukul, "mukul", true, true);

        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(sairaj);
        // mukul is on leave, so the turn passes to devashish.
        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(devashish);

        stubMember(mukul, "mukul", false, true);
        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(sairaj);
        assertThat(service.tryAssign(tenantId, unassignedLead(), sairaj).userId()).isEqualTo(mukul);
    }

    @Test
    void fallsBackToManagerWithoutMovingPointerWhenNobodyIsEligible() {
        rule = new AssignmentRuleEntity(rule.getId(), tenantId, "Ofin global", 10, true, true,
                null, null, false, false, null, true, "MANAGER", manager, sairaj,
                clock.instant(), clock.instant());
        when(ruleRepository.findByTenantIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(tenantId))
                .thenReturn(List.of(rule));
        when(ruleRepository.findByIdAndTenantIdForUpdate(rule.getId(), tenantId))
                .thenReturn(Optional.of(rule));
        pool(sairaj, mukul, devashish);
        stubMember(sairaj, "Sairaj khandagale", true, true);
        stubMember(mukul, "mukul", true, true);
        stubMember(devashish, "Devashish shahakar", true, true);

        AssignmentService.Result result = service.tryAssign(tenantId, unassignedLead(), sairaj);

        assertThat(result.assigned()).isTrue();
        assertThat(result.userId()).isEqualTo(manager);
        assertThat(result.reason()).isEqualTo("FALLBACK");
        assertThat(rule.getLastUserId()).isEqualTo(sairaj);
        verify(ruleRepository, never()).save(any());
    }

    @Test
    void leavesLeadUnassignedAndAuditsWhenNoRuleIsEligible() {
        pool(sairaj, mukul, devashish);
        stubMember(sairaj, "Sairaj khandagale", true, true);
        stubMember(mukul, "mukul", true, true);
        stubMember(devashish, "Devashish shahakar", true, true);

        AssignmentService.Result result = service.tryAssign(tenantId, unassignedLead(), sairaj);

        assertThat(result.assigned()).isFalse();
        assertThat(result.reason()).isEqualTo("NO_ELIGIBLE");
        verify(auditService).record(eq(tenantId), eq(sairaj), eq("ASSIGNMENT_NO_ELIGIBLE"), eq("LEAD"),
                any(UUID.class), eq(null), any(), eq(null));
    }
}
