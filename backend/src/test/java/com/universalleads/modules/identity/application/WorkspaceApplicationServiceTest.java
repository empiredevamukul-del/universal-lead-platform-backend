package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.common.security.CurrentPrincipal;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.api.dto.CreateWorkspaceRequest;
import com.universalleads.modules.identity.api.dto.WorkspaceSummary;
import com.universalleads.modules.identity.domain.DomainEnums.UserStatus;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.TenantRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceApplicationServiceTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private UserAccountRepository userRepository;
    @Mock
    private SessionRepository sessionRepository;
    @Mock
    private SessionApplicationService sessionApplicationService;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;
    @Mock
    private CurrentContext currentContext;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
    private WorkspaceApplicationService service;

    @BeforeEach
    void setUp() {
        service = new WorkspaceApplicationService(tenantRepository, membershipRepository, userRepository,
                sessionRepository, sessionApplicationService, authorizationService, auditService, currentContext,
                eventPublisher, clock);
    }

    @Test
    void createWorkspaceMakesCreatorOwner() {
        UUID userId = UUID.randomUUID();
        UserAccountEntity user = new UserAccountEntity(userId, "owner@example.com", "Owner", "hash",
                UserStatus.ACTIVE, "Asia/Kolkata", clock.instant(), clock.instant());
        when(currentContext.requireUserId()).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        WorkspaceSummary summary = service.createWorkspace(
                new CreateWorkspaceRequest("Brokers Workspace", "brokers-workspace", "Asia/Kolkata", "en-IN"));

        assertThat(summary.role()).isEqualTo("OWNER");
        ArgumentCaptor<MembershipEntity> captor = ArgumentCaptor.forClass(MembershipEntity.class);
        verify(membershipRepository).save(captor.capture());
        assertThat(captor.getValue().getRole().name()).isEqualTo("OWNER");
        verify(auditService).record(any(), any(), anyString(), anyString(), any(), any(), any(), any());
        ArgumentCaptor<com.universalleads.modules.identity.api.WorkspaceCreatedEvent> event =
                ArgumentCaptor.forClass(com.universalleads.modules.identity.api.WorkspaceCreatedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().ownerUserId()).isEqualTo(userId);
    }

    @Test
    void switchToWorkspaceWithoutMembershipIsForbidden() {
        UUID userId = UUID.randomUUID();
        UUID foreignTenantId = UUID.randomUUID();
        CurrentPrincipal principal = new CurrentPrincipal(userId, "user@example.com", UUID.randomUUID(), null);
        when(currentContext.requirePrincipal()).thenReturn(principal);
        doThrow(AppException.forbidden("FORBIDDEN", "no access"))
                .when(authorizationService).requirePermission(userId, foreignTenantId, Permission.WORKSPACE_READ);

        assertThatThrownBy(() -> service.switchWorkspace(foreignTenantId, "csrf"))
                .isInstanceOf(AppException.class);

        verify(sessionRepository, org.mockito.Mockito.never()).findById(any());
    }
}
