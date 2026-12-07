package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.SessionResponse;
import com.universalleads.modules.identity.api.dto.WorkspaceSummary;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.SessionEntity;
import com.universalleads.modules.identity.domain.TenantEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.TenantRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SessionApplicationService {

    private final UserAccountRepository userRepository;
    private final MembershipRepository membershipRepository;
    private final TenantRepository tenantRepository;
    private final SessionRepository sessionRepository;
    private final SecureTokenService tokenService;
    private final Clock clock;
    private final Duration sessionLifetime;

    public SessionApplicationService(
            UserAccountRepository userRepository,
            MembershipRepository membershipRepository,
            TenantRepository tenantRepository,
            SessionRepository sessionRepository,
            SecureTokenService tokenService,
            Clock clock,
            @Value("${app.security.session-hours}") long sessionHours
    ) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.tenantRepository = tenantRepository;
        this.sessionRepository = sessionRepository;
        this.tokenService = tokenService;
        this.clock = clock;
        this.sessionLifetime = Duration.ofHours(sessionHours);
    }

    @Transactional
    public LoginResult create(UUID userId, String csrfToken) {
        UserAccountEntity user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_FAILED", "Invalid email or password."));
        List<WorkspaceSummary> workspaces = workspacesFor(userId);
        UUID activeTenantId = workspaces.size() == 1 ? workspaces.get(0).id() : null;
        Instant now = clock.instant();
        String rawToken = tokenService.generateToken();
        SessionEntity session = new SessionEntity(
                UUID.randomUUID(), userId, activeTenantId, tokenService.hash(rawToken), tokenService.hash(csrfToken),
                now, now, now.plus(sessionLifetime));
        sessionRepository.save(session);
        return new LoginResult(response(user, session, csrfToken, workspaces), rawToken);
    }

    @Transactional
    public LoginResult rotate(SessionEntity session, UUID activeTenantId, String csrfToken) {
        UserAccountEntity user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_REQUIRED", "Authentication is required."));
        Instant now = clock.instant();
        String rawToken = tokenService.generateToken();
        session.rotate(tokenService.hash(rawToken), tokenService.hash(csrfToken), activeTenantId, now, now.plus(sessionLifetime));
        sessionRepository.save(session);
        return new LoginResult(response(user, session, csrfToken, workspacesFor(user.getId())), rawToken);
    }

    @Transactional(readOnly = true)
    public SessionResponse current(SessionEntity session, String csrfToken) {
        UserAccountEntity user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_REQUIRED", "Authentication is required."));
        return response(user, session, csrfToken, workspacesFor(user.getId()));
    }

    @Transactional(readOnly = true)
    public List<WorkspaceSummary> workspacesFor(UUID userId) {
        return membershipRepository.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE).stream()
                .map(membership -> tenantRepository.findById(membership.getTenantId())
                        .filter(tenant -> tenant.getStatus().name().equals("ACTIVE"))
                        .map(tenant -> new WorkspaceSummary(
                                tenant.getId(), tenant.getName(), tenant.getSlug(),
                                membership.getRole().name(), tenant.getTimezone(), tenant.getLocale())))
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    private SessionResponse response(UserAccountEntity user, SessionEntity session, String csrfToken,
                                     List<WorkspaceSummary> workspaces) {
        return new SessionResponse(
                user.getId(), user.getEmail(), user.getFullName(), session.getActiveTenantId(),
                workspaces, csrfToken, session.getExpiresAt(), session.getActiveTenantId() == null);
    }
}
