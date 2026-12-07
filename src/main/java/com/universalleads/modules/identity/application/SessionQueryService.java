package com.universalleads.modules.identity.application;

import com.universalleads.common.security.SessionResolver;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.domain.DomainEnums.UserStatus;
import com.universalleads.modules.identity.domain.SessionEntity;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class SessionQueryService implements SessionResolver {

    private final SessionRepository sessionRepository;
    private final UserAccountRepository userRepository;
    private final MembershipRepository membershipRepository;
    private final SecureTokenService tokenService;
    private final Clock clock;

    public SessionQueryService(SessionRepository sessionRepository,
                               UserAccountRepository userRepository,
                               MembershipRepository membershipRepository,
                               SecureTokenService tokenService,
                               Clock clock) {
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ResolvedSession resolve(String rawToken) {
        String tokenHash = tokenService.hash(rawToken);
        return sessionRepository.findByTokenHashAndRevokedAtIsNull(tokenHash)
                .filter(session -> session.isValid(clock.instant()))
                .filter(this::userIsActive)
                .map(this::toResolvedSession)
                .orElse(null);
    }

    private boolean userIsActive(SessionEntity session) {
        return userRepository.findById(session.getUserId())
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .isPresent();
    }

    private ResolvedSession toResolvedSession(SessionEntity session) {
        // Active tenant comes from the server-side session and must still have an active membership.
        java.util.UUID activeTenantId = null;
        if (session.getActiveTenantId() != null && membershipRepository
                .findByTenantIdAndUserIdAndStatus(session.getActiveTenantId(), session.getUserId(), MembershipStatus.ACTIVE)
                .isPresent()) {
            activeTenantId = session.getActiveTenantId();
        }
        String email = userRepository.findById(session.getUserId()).orElseThrow().getEmail();
        return new ResolvedSession(session.getUserId(), email, session.getId(), activeTenantId);
    }
}
