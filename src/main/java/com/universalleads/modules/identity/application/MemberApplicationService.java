package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.api.MemberService;
import com.universalleads.modules.identity.api.dto.AcceptInvitationRequest;
import com.universalleads.modules.identity.api.dto.InvitationPreviewResponse;
import com.universalleads.modules.identity.api.dto.InvitationResponse;
import com.universalleads.modules.identity.api.dto.InviteMemberRequest;
import com.universalleads.modules.identity.api.dto.MemberResponse;
import com.universalleads.modules.identity.api.dto.UpdateAvailabilityRequest;
import com.universalleads.modules.identity.api.dto.UpdateMemberRequest;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipRole;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.domain.InvitationEntity;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.TenantEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.InvitationRepository;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.TenantRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class MemberApplicationService implements MemberService {

    private final MembershipRepository membershipRepository;
    private final UserAccountRepository userRepository;
    private final InvitationRepository invitationRepository;
    private final TenantRepository tenantRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final CurrentContext currentContext;
    private final SecureTokenService tokenService;
    private final Clock clock;
    private final java.time.Duration invitationLifetime;

    public MemberApplicationService(
            MembershipRepository membershipRepository,
            UserAccountRepository userRepository,
            InvitationRepository invitationRepository,
            TenantRepository tenantRepository,
            AuthorizationService authorizationService,
            AuditService auditService,
            CurrentContext currentContext,
            SecureTokenService tokenService,
            Clock clock,
            @Value("${app.security.invite-hours}") long inviteHours
    ) {
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.invitationRepository = invitationRepository;
        this.tenantRepository = tenantRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.currentContext = currentContext;
        this.tokenService = tokenService;
        this.clock = clock;
        this.invitationLifetime = java.time.Duration.ofHours(inviteHours);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers() {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, Permission.MEMBER_READ);
        return membershipRepository.findByTenantIdAndStatus(tenantId, MembershipStatus.ACTIVE).stream()
                .map(membership -> {
                    UserAccountEntity user = userRepository.findById(membership.getUserId())
                            .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "Member account is unavailable."));
                    return response(membership, user);
                })
                .toList();
    }

    @Override
    @Transactional
    public InvitationResponse invite(InviteMemberRequest request) {
        UUID tenantId = currentContext.requireActiveTenantId();
        UUID actorId = currentContext.requireUserId();
        authorizationService.requirePermission(actorId, tenantId, Permission.MEMBER_INVITE);
        MembershipRole role = parseInviteRole(request.role());
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserAccountEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> AppException.unprocessable("USER_NOT_REGISTERED", "The invitee must register first."));
        if (membershipRepository.existsByTenantIdAndUserIdAndStatus(tenantId, user.getId(), MembershipStatus.ACTIVE)) {
            throw AppException.conflict("ALREADY_A_MEMBER", "This user is already an active member.");
        }
        if (invitationRepository.existsByTenantIdAndEmailAndAcceptedAtIsNullAndRevokedAtIsNull(tenantId, email)) {
            throw AppException.conflict("INVITATION_PENDING", "An invitation is already pending for this email.");
        }
        Instant now = clock.instant();
        String rawToken = tokenService.generateToken();
        InvitationEntity invitation = new InvitationEntity(
                UUID.randomUUID(), tenantId, email, role, tokenService.hash(rawToken), actorId, now, now.plus(invitationLifetime));
        invitationRepository.save(invitation);
        auditService.record(tenantId, actorId, "MEMBER_INVITED", "INVITATION", invitation.getId(),
                null, Map.of("role", role.name()), null);
        return new InvitationResponse(invitation.getId(), tenantId, email, role.name(), rawToken, invitation.getExpiresAt());
    }

    @Override
    @Transactional
    public MemberResponse update(UUID membershipId, UpdateMemberRequest request) {
        UUID tenantId = currentContext.requireActiveTenantId();
        UUID actorId = currentContext.requireUserId();
        authorizationService.requirePermission(actorId, tenantId, Permission.MEMBER_MANAGE);
        MembershipEntity membership = membershipRepository.findByIdAndTenantId(membershipId, tenantId)
                .orElseThrow(() -> AppException.notFound("MEMBER_NOT_FOUND", "Member is not available in this workspace."));
        if (membership.getUserId().equals(actorId)) {
            throw AppException.unprocessable("SELF_CHANGE_BLOCKED", "Use a separate owner action to change your own role.");
        }
        Instant now = clock.instant();
        MembershipRole beforeRole = membership.getRole();
        if (request.action() == null) {
            membership.setAvailability(request.onLeave(), request.checkedIn(), now);
            membershipRepository.save(membership);
            auditService.record(tenantId, actorId, "MEMBER_AVAILABILITY_CHANGED", "MEMBERSHIP", membership.getId(),
                    Map.of("onLeave", membership.isOnLeave(), "checkedIn", membership.isCheckedIn()),
                    Map.of("onLeave", request.onLeave() == null ? membership.isOnLeave() : request.onLeave(),
                            "checkedIn", request.checkedIn() == null ? membership.isCheckedIn() : request.checkedIn()),
                    null);
            UserAccountEntity availabilityUser = userRepository.findById(membership.getUserId())
                    .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "Member account is unavailable."));
            return response(membership, availabilityUser);
        }
        if ("INACTIVE".equals(request.action())) {
            ensureOwnerCanBeRemoved(tenantId, beforeRole);
            membership.deactivate(now);
            auditService.record(tenantId, actorId, "MEMBER_DEACTIVATED", "MEMBERSHIP", membership.getId(),
                    Map.of("role", beforeRole.name()), Map.of("status", "INACTIVE"), null);
        } else {
            MembershipRole newRole = MembershipRole.valueOf(request.action());
            ensureOwnerCanBeRemoved(tenantId, beforeRole);
            membership.setAvailability(request.onLeave(), request.checkedIn(), now);
            membership.changeRole(newRole, now);
            auditService.record(tenantId, actorId, "MEMBER_ROLE_CHANGED", "MEMBERSHIP", membership.getId(),
                    Map.of("role", beforeRole.name()), Map.of("role", newRole.name()), null);
        }
        membershipRepository.save(membership);
        UserAccountEntity user = userRepository.findById(membership.getUserId())
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "Member account is unavailable."));
        return response(membership, user);
    }

    @Override
    @Transactional(readOnly = true)
    public InvitationPreviewResponse previewInvitation(String token) {
        InvitationEntity invitation = requireAcceptableInvitation(token);
        TenantEntity tenant = tenantRepository.findById(invitation.getTenantId())
                .orElseThrow(() -> AppException.notFound("INVITATION_NOT_FOUND", "Invitation is invalid or expired."));
        return new InvitationPreviewResponse(
                invitation.getId(),
                tenant.getId(),
                tenant.getName(),
                tenant.getSlug(),
                invitation.getEmail(),
                invitation.getRole().name(),
                invitation.getExpiresAt());
    }

    @Override
    @Transactional
    public MemberResponse acceptInvitation(AcceptInvitationRequest request) {
        return acceptInvitation(request.token());
    }

    @Override
    @Transactional
    public MemberResponse acceptInvitation(String token) {
        UUID userId = currentContext.requireUserId();
        InvitationEntity invitation = requireAcceptableInvitation(token);
        UserAccountEntity user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_REQUIRED", "Authentication is required."));
        if (!user.getEmail().equalsIgnoreCase(invitation.getEmail())) {
            throw AppException.forbidden("INVITATION_EMAIL_MISMATCH", "This invitation was sent to a different email address.");
        }
        if (membershipRepository.existsByTenantIdAndUserIdAndStatus(
                invitation.getTenantId(), user.getId(), MembershipStatus.ACTIVE)) {
            throw AppException.conflict("ALREADY_A_MEMBER", "You are already an active member of this workspace.");
        }
        Instant now = clock.instant();
        MembershipEntity membership = new MembershipEntity(
                UUID.randomUUID(), invitation.getTenantId(), user.getId(), invitation.getRole(), MembershipStatus.ACTIVE, now, now);
        membershipRepository.save(membership);
        invitation.accept(now);
        invitationRepository.save(invitation);
        auditService.record(invitation.getTenantId(), user.getId(), "INVITATION_ACCEPTED", "MEMBERSHIP", membership.getId(),
                null, Map.of("role", membership.getRole().name()), null);
        return response(membership, user);
    }

    private InvitationEntity requireAcceptableInvitation(String token) {
        return invitationRepository.findByTokenHash(tokenService.hash(token.trim()))
                .filter(value -> value.isAcceptable(clock.instant()))
                .orElseThrow(() -> AppException.notFound("INVITATION_NOT_FOUND", "Invitation is invalid or expired."));
    }

    private void ensureOwnerCanBeRemoved(UUID tenantId, MembershipRole role) {
        if (role == MembershipRole.OWNER
                && membershipRepository.countByTenantIdAndRoleAndStatus(tenantId, MembershipRole.OWNER, MembershipStatus.ACTIVE) <= 1) {
            throw AppException.conflict("LAST_OWNER", "A workspace must retain at least one active owner.");
        }
    }

    private MembershipRole parseInviteRole(String role) {
        try {
            MembershipRole parsed = MembershipRole.valueOf(role.trim().toUpperCase(Locale.ROOT));
            if (parsed == MembershipRole.OWNER) {
                throw AppException.unprocessable("OWNER_INVITE_BLOCKED", "Owners cannot be invited; ownership transfer is a separate action.");
            }
            return parsed;
        } catch (IllegalArgumentException ex) {
            throw AppException.badRequest("INVALID_ROLE", "Role must be ADMIN, MANAGER or EMPLOYEE.");
        }
    }

    @Override
    @Transactional
    public MemberResponse updateOwnAvailability(UpdateAvailabilityRequest request) {
        UUID tenantId = currentContext.requireActiveTenantId();
        UUID actorId = currentContext.requireUserId();
        authorizationService.requirePermission(actorId, tenantId, Permission.MEMBER_READ);
        MembershipEntity membership = membershipRepository
                .findByTenantIdAndUserIdAndStatus(tenantId, actorId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> AppException.notFound("MEMBER_NOT_FOUND", "Membership is not available in this workspace."));
        membership.setAvailability(request.onLeave(), request.checkedIn(), clock.instant());
        membershipRepository.save(membership);
        UserAccountEntity user = userRepository.findById(actorId)
                .orElseThrow(() -> AppException.notFound("USER_NOT_FOUND", "Member account is unavailable."));
        return response(membership, user);
    }

    private MemberResponse response(MembershipEntity membership, UserAccountEntity user) {
        return new MemberResponse(membership.getId(), user.getId(), user.getEmail(), user.getFullName(),
                membership.getRole().name(), membership.getStatus().name(),
                membership.isOnLeave(), membership.isCheckedIn());
    }
}
