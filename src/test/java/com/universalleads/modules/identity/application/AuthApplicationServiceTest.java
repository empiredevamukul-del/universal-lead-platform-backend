package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.common.security.CurrentPrincipal;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.identity.api.dto.LoginRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.RegisterRequest;
import com.universalleads.modules.identity.api.dto.SessionResponse;
import com.universalleads.modules.identity.domain.DomainEnums.UserStatus;
import com.universalleads.modules.identity.domain.SessionEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceTest {

    @Mock
    private UserAccountRepository userRepository;
    @Mock
    private SessionRepository sessionRepository;
    @Mock
    private com.universalleads.modules.identity.application.SessionApplicationService sessionApplicationService;
    @Mock
    private AuditService auditService;
    @Mock
    private CurrentContext currentContext;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
    private com.universalleads.modules.identity.application.AuthApplicationService service;

    @BeforeEach
    void setUp() {
        service = new AuthApplicationService(userRepository, sessionRepository, passwordEncoder,
                sessionApplicationService, auditService, currentContext, clock, "Asia/Kolkata");
    }

    @Test
    void loginRejectsWrongPassword() {
        UserAccountEntity user = user("user@example.com", passwordEncoder.encode("correct-password"), UserStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login(new LoginRequest("user@example.com", "wrong-password"), "csrf"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).status()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void loginRejectsDisabledUser() {
        UserAccountEntity user = user("user@example.com", passwordEncoder.encode("correct-password"), UserStatus.DISABLED);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login(new LoginRequest("user@example.com", "correct-password"), "csrf"))
                .isInstanceOf(AppException.class);
    }

    @Test
    void loginCreatesServerSessionAndReturnsCsrfToken() {
        UserAccountEntity user = user("user@example.com", passwordEncoder.encode("correct-password"), UserStatus.ACTIVE);
        SessionResponse response = new SessionResponse(user.getId(), user.getEmail(), user.getFullName(),
                null, List.of(), "csrf", clock.instant().plusSeconds(60), true);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(sessionApplicationService.create(user.getId(), "csrf")).thenReturn(new LoginResult(response, "raw-token"));

        LoginResult result = service.login(new LoginRequest("user@example.com", "correct-password"), "csrf");

        assertThat(result.rawToken()).isEqualTo("raw-token");
        assertThat(result.session().csrfToken()).isEqualTo("csrf");
        verify(auditService).record(any(), any(), anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("user@example.com", "Test User", "long-enough-password")))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).status()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void logoutRevokesTheServerSession() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();
        SessionEntity session = new SessionEntity(sessionId, userId, tenantId, "hash", "csrf",
                clock.instant(), clock.instant(), clock.instant().plusSeconds(3600));
        when(currentContext.requirePrincipal()).thenReturn(new CurrentPrincipal(userId, "user@example.com", sessionId, tenantId));
        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        service.logout();

        assertThat(session.getRevokedAt()).isEqualTo(clock.instant());
        verify(sessionRepository).save(session);
    }

    private UserAccountEntity user(String email, String hash, UserStatus status) {
        return new UserAccountEntity(UUID.randomUUID(), email, "Test User", hash, status,
                "Asia/Kolkata", clock.instant(), clock.instant());
    }
}
