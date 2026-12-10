package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.identity.api.dto.InvitationPreviewResponse;
import com.universalleads.modules.identity.api.dto.InviteMemberRequest;
import com.universalleads.modules.identity.api.dto.MemberResponse;
import com.universalleads.modules.identity.api.dto.UpdateMemberRequest;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipRole;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.domain.DomainEnums.TenantStatus;
import com.universalleads.modules.identity.domain.DomainEnums.UserStatus;
import com.universalleads.modules.identity.domain.InvitationEntity;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.TenantEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.InvitationRepository;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.TenantRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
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
    private TenantRepository tenantRepository;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;
    @Mock
    private CurrentContext currentContext;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
    private final SecureTokenService tokenService = new SecureTokenService();
    private MemberApplicationService service;

    @BeforeEach
    void setUp() {
        service = new MemberApplicationService(membershipRepository, userRepository, invitationRepository,
                tenantRepository, authorizationService, auditService, currentContext, tokenService, clock, 72);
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

    @Test
    void previewReturnsWorkspaceAndRoleForValidToken() {
        UUID tenantId = UUID.randomUUID();
        String rawToken = "invite-token";
        Instant now = clock.instant();
        InvitationEntity invitation = new InvitationEntity(UUID.randomUUID(), tenantId, "invitee@example.com",
                MembershipRole.EMPLOYEE, tokenService.hash(rawToken), UUID.randomUUID(), now, now.plusSeconds(3600));
        TenantEntity tenant = new TenantEntity(tenantId, "Acme Realty", "acme-realty", "Asia/Kolkata", "en-IN",
                TenantStatus.ACTIVE, now, now);
        when(invitationRepository.findByTokenHash(tokenService.hash(rawToken))).thenReturn(Optional.of(invitation));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        InvitationPreviewResponse preview = service.previewInvitation("  " + rawToken + "  ");

        assertThat(preview.tenantId()).isEqualTo(tenantId);
        assertThat(preview.workspaceName()).isEqualTo("Acme Realty");
        assertThat(preview.workspaceSlug()).isEqualTo("acme-realty");
        assertThat(preview.email()).isEqualTo("invitee@example.com");
        assertThat(preview.role()).isEqualTo("EMPLOYEE");
        assertThat(preview.expiresAt()).isEqualTo(invitation.getExpiresAt());
    }

    @Test
    void previewRejectsExpiredToken() {
        UUID tenantId = UUID.randomUUID();
        String rawToken = "expired-token";
        Instant now = clock.instant();
        InvitationEntity invitation = new InvitationEntity(UUID.randomUUID(), tenantId, "invitee@example.com",
                MembershipRole.EMPLOYEE, tokenService.hash(rawToken), UUID.randomUUID(), now.minusSeconds(7200), now.minusSeconds(1));
        when(invitationRepository.findByTokenHash(tokenService.hash(rawToken))).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.previewInvitation(rawToken))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVITATION_NOT_FOUND"));
    }

    @Test
    void acceptByLinkCreatesMembershipForMatchingEmail() {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String rawToken = "accept-token";
        Instant now = clock.instant();
        InvitationEntity invitation = new InvitationEntity(UUID.randomUUID(), tenantId, "invitee@example.com",
                MembershipRole.MANAGER, tokenService.hash(rawToken), UUID.randomUUID(), now, now.plusSeconds(3600));
        UserAccountEntity user = new UserAccountEntity(userId, "invitee@example.com", "Invitee", "hash",
                UserStatus.ACTIVE, "Asia/Kolkata", now, now);
        when(currentContext.requireUserId()).thenReturn(userId);
        when(invitationRepository.findByTokenHash(tokenService.hash(rawToken))).thenReturn(Optional.of(invitation));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(membershipRepository.existsByTenantIdAndUserIdAndStatus(
                tenantId, userId, MembershipStatus.ACTIVE)).thenReturn(false);

        MemberResponse response = service.acceptInvitation(rawToken);

        assertThat(response.email()).isEqualTo("invitee@example.com");
        assertThat(response.role()).isEqualTo("MANAGER");
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(membershipRepository).save(any(MembershipEntity.class));
        verify(invitationRepository).save(invitation);
    }

    @Test
    void acceptByLinkRejectsMismatchedEmail() {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String rawToken = "mismatch-token";
        Instant now = clock.instant();
        InvitationEntity invitation = new InvitationEntity(UUID.randomUUID(), tenantId, "invitee@example.com",
                MembershipRole.EMPLOYEE, tokenService.hash(rawToken), UUID.randomUUID(), now, now.plusSeconds(3600));
        UserAccountEntity otherUser = new UserAccountEntity(userId, "someone-else@example.com", "Other", "hash",
                UserStatus.ACTIVE, "Asia/Kolkata", now, now);
        when(currentContext.requireUserId()).thenReturn(userId);
        when(invitationRepository.findByTokenHash(tokenService.hash(rawToken))).thenReturn(Optional.of(invitation));
        when(userRepository.findById(userId)).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> service.acceptInvitation(rawToken))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVITATION_EMAIL_MISMATCH"));
    }
}
