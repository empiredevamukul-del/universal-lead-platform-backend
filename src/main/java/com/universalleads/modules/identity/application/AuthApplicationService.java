package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.common.security.CurrentPrincipal;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.identity.api.AuthService;
import com.universalleads.modules.identity.api.dto.*;
import com.universalleads.modules.identity.api.dto.LoginRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.RegisterRequest;
import com.universalleads.modules.identity.api.dto.UserResponse;
import com.universalleads.modules.identity.domain.DomainEnums.UserStatus;
import com.universalleads.modules.identity.domain.SessionEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthApplicationService implements AuthService {

    private final UserAccountRepository userRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.universalleads.modules.identity.application.SessionApplicationService sessionApplicationService;
    private final AuditService auditService;
    private final CurrentContext currentContext;
    private final Clock clock;
    private final String defaultTimezone;

    public AuthApplicationService(
            UserAccountRepository userRepository,
            SessionRepository sessionRepository,
            PasswordEncoder passwordEncoder,
            com.universalleads.modules.identity.application.SessionApplicationService sessionApplicationService,
            AuditService auditService,
            CurrentContext currentContext,
            Clock clock,
            @Value("${app.defaults.timezone}") String defaultTimezone
    ) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionApplicationService = sessionApplicationService;
        this.auditService = auditService;
        this.currentContext = currentContext;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw AppException.conflict("EMAIL_ALREADY_REGISTERED", "An account with this email already exists.");
        }
        UserAccountEntity user = new UserAccountEntity(
                UUID.randomUUID(), email, request.fullName().trim(), passwordEncoder.encode(request.password()),
                UserStatus.ACTIVE, defaultTimezone, clock.instant(), clock.instant());
        userRepository.save(user);
        auditService.record(null, user.getId(), "USER_REGISTERED", "USER", user.getId(),
                null, Map.of("outcome", "SUCCESS"), null);
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName());
    }

    @Override
    @Transactional
    public LoginResult login(LoginRequest request, String csrfToken) {
        UserAccountEntity user = userRepository.findByEmailIgnoreCase(normalize(request.email()))
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_FAILED", "Invalid email or password."));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw AppException.unauthorized("AUTHENTICATION_FAILED", "Invalid email or password.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw AppException.unauthorized("AUTHENTICATION_FAILED", "Invalid email or password.");
        }
        LoginResult result = sessionApplicationService.create(user.getId(), csrfToken);
        auditService.record(result.session().activeTenantId(), user.getId(), "LOGIN_SUCCESS", "USER", user.getId(),
                null, Map.of("outcome", "SUCCESS"), null);
        return result;
    }



    @Override
    @Transactional
    public void logout() {
        CurrentPrincipal principal = currentContext.requirePrincipal();
        SessionEntity session = sessionRepository.findById(principal.sessionId())
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_REQUIRED", "Authentication is required."));
        session.revoke(clock.instant());
        sessionRepository.save(session);
        auditService.record(principal.activeTenantId(), principal.userId(), "LOGOUT", "USER", principal.userId(),
                null, Map.of("outcome", "SUCCESS"), null);
    }

    @Override
    @Transactional(readOnly = true)
    public SessionResponse currentSession(String csrfToken) {
        CurrentPrincipal principal = currentContext.requirePrincipal();
        SessionEntity session = sessionRepository.findById(principal.sessionId())
                .filter(value -> value.isValid(clock.instant()))
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_REQUIRED", "Session is no longer valid."));
        return sessionApplicationService.current(session, csrfToken);
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
