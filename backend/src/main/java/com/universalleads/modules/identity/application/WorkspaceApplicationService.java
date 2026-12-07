package com.universalleads.modules.identity.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.common.security.CurrentPrincipal;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.api.WorkspaceCreatedEvent;
import com.universalleads.modules.identity.api.WorkspaceService;
import com.universalleads.modules.identity.api.dto.CreateWorkspaceRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.WorkspaceSummary;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipRole;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.domain.DomainEnums.TenantStatus;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.SessionEntity;
import com.universalleads.modules.identity.domain.TenantEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.domain.DomainEnums.UserStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.TenantRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class WorkspaceApplicationService implements WorkspaceService {

    private final TenantRepository tenantRepository;
    private final MembershipRepository membershipRepository;
    private final UserAccountRepository userRepository;
    private final SessionRepository sessionRepository;
    private final SessionApplicationService sessionApplicationService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final CurrentContext currentContext;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public WorkspaceApplicationService(
            TenantRepository tenantRepository,
            MembershipRepository membershipRepository,
            UserAccountRepository userRepository,
            SessionRepository sessionRepository,
            SessionApplicationService sessionApplicationService,
            AuthorizationService authorizationService,
            AuditService auditService,
            CurrentContext currentContext,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.tenantRepository = tenantRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.sessionApplicationService = sessionApplicationService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.currentContext = currentContext;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceSummary> listWorkspaces() {
        return sessionApplicationService.workspacesFor(currentContext.requireUserId());
    }

    @Override
    @Transactional
    public WorkspaceSummary createWorkspace(CreateWorkspaceRequest request) {
        UUID userId = currentContext.requireUserId();
        UserAccountEntity user = userRepository.findById(userId)
                .filter(value -> value.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> AppException.forbidden("FORBIDDEN", "User account is not active."));
        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (tenantRepository.existsBySlugIgnoreCase(slug)) {
            throw AppException.conflict("WORKSPACE_SLUG_TAKEN", "That workspace URL is already in use.");
        }
        validateTimezone(request.timezone());
        java.time.Instant now = clock.instant();
        TenantEntity tenant = new TenantEntity(
                UUID.randomUUID(), request.name().trim(), slug, request.timezone().trim(), request.locale().trim(),
                TenantStatus.ACTIVE, now, now);
        tenantRepository.saveAndFlush(tenant);
        membershipRepository.save(new MembershipEntity(
                UUID.randomUUID(), tenant.getId(), user.getId(), MembershipRole.OWNER, MembershipStatus.ACTIVE, now, now));
        auditService.record(tenant.getId(), userId, "WORKSPACE_CREATED", "TENANT", tenant.getId(),
                null, Map.of("slug", slug), null);
        eventPublisher.publishEvent(new WorkspaceCreatedEvent(
                tenant.getId(), user.getId(), tenant.getName(), tenant.getSlug(),
                tenant.getTimezone(), tenant.getLocale(), now));
        return new WorkspaceSummary(tenant.getId(), tenant.getName(), tenant.getSlug(), "OWNER",
                tenant.getTimezone(), tenant.getLocale());
    }

    @Override
    @Transactional
    public LoginResult switchWorkspace(UUID tenantId, String csrfToken) {
        CurrentPrincipal principal = currentContext.requirePrincipal();
        authorizationService.requirePermission(principal.userId(), tenantId, Permission.WORKSPACE_READ);
        TenantEntity tenant = tenantRepository.findById(tenantId)
                .filter(value -> value.getStatus() == TenantStatus.ACTIVE)
                .orElseThrow(() -> AppException.notFound("WORKSPACE_NOT_FOUND", "Workspace is not available."));
        SessionEntity session = sessionRepository.findById(principal.sessionId())
                .filter(value -> value.isValid(clock.instant()))
                .orElseThrow(() -> AppException.unauthorized("AUTHENTICATION_REQUIRED", "Session is no longer valid."));
        LoginResult result = sessionApplicationService.rotate(session, tenant.getId(), csrfToken);
        auditService.record(tenant.getId(), principal.userId(), "WORKSPACE_SWITCHED", "SESSION", session.getId(),
                Map.of("previousTenantId", String.valueOf(principal.activeTenantId())), Map.of("tenantId", String.valueOf(tenant.getId())), null);
        return result;
    }

    private void validateTimezone(String timezone) {
        try {
            ZoneId.of(timezone);
        } catch (RuntimeException ex) {
            throw AppException.badRequest("INVALID_TIMEZONE", "Use a valid IANA timezone such as Asia/Kolkata.");
        }
    }
}
