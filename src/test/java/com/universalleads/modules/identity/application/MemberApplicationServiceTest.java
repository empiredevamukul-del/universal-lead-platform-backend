package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.identity.api.dto.InviteMemberRequest;
import com.universalleads.modules.identity.api.dto.UpdateMemberRequest;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipRole;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.infrastructure.InvitationRepository;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberApplicationServiceTest {

    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private UserAccountRepository userRepository;
    @Mock
    private InvitationRepository invitationRepository;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;
    @Mock
    private CurrentContext currentContext;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
    private MemberApplicationService service;

    @BeforeEach
    void setUp() {
        service = new MemberApplicationService(membershipRepository, userRepository, invitationRepository,
                authorizationService, auditService, currentContext, new SecureTokenService(), clock, 72);
    }

    @Test
    void ownerRoleCannotBeInvited() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        when(currentContext.requireActiveTenantId()).thenReturn(tenantId);
        when(currentContext.requireUserId()).thenReturn(actorId);

        assertThatThrownBy(() -> service.invite(new InviteMemberRequest("new@example.com", "OWNER")))
                .isInstanceOf(AppException.class);
    }

    @Test
    void lastOwnerCannotBeDeactivated() {
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID membershipId = UUID.randomUUID();
        MembershipEntity owner = new MembershipEntity(membershipId, tenantId, UUID.randomUUID(),
                MembershipRole.OWNER, MembershipStatus.ACTIVE, clock.instant(), clock.instant());
        when(currentContext.requireActiveTenantId()).thenReturn(tenantId);
        when(currentContext.requireUserId()).thenReturn(actorId);
        when(membershipRepository.findByIdAndTenantId(membershipId, tenantId)).thenReturn(Optional.of(owner));
        when(membershipRepository.countByTenantIdAndRoleAndStatus(
                tenantId, MembershipRole.OWNER, MembershipStatus.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> service.update(membershipId, new UpdateMemberRequest("INACTIVE")))
                .isInstanceOf(AppException.class);
    }
}
