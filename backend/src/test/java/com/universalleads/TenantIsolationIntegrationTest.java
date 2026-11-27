package com.universalleads;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentPrincipal;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.api.WorkspaceService;
import com.universalleads.modules.identity.domain.DomainEnums;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.SessionEntity;
import com.universalleads.modules.identity.domain.TenantEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.SessionRepository;
import com.universalleads.modules.identity.infrastructure.TenantRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class TenantIsolationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UserAccountRepository userRepository;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private MembershipRepository membershipRepository;
    @Autowired
    private SessionRepository sessionRepository;
    @Autowired
    private AuthorizationService authorizationService;
    @Autowired
    private WorkspaceService workspaceService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void flywayMigrationsCreateCoreTables() {
        List<String> tables = jdbcTemplate.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);

        assertThat(tables).contains("tenants", "users", "memberships", "sessions", "invitations", "audit_events");
    }

    @Test
    void membershipLookupNeverGrantsCrossTenantPermission() {
        UserAccountEntity user = createUser("scope-user@example.com");
        TenantEntity tenantA = createTenant("tenant-a");
        TenantEntity tenantB = createTenant("tenant-b");
        createMembership(user, tenantA, DomainEnums.MembershipRole.EMPLOYEE);

        assertThat(authorizationService.hasPermission(user.getId(), tenantA.getId(), Permission.WORKSPACE_READ)).isTrue();
        assertThat(authorizationService.hasPermission(user.getId(), tenantB.getId(), Permission.WORKSPACE_READ)).isFalse();
    }

    @Test
    void switchingToForeignWorkspaceIsForbidden() {
        UserAccountEntity user = createUser("switch-user@example.com");
        TenantEntity tenantA = createTenant("switch-tenant-a");
        TenantEntity tenantB = createTenant("switch-tenant-b");
        createMembership(user, tenantA, DomainEnums.MembershipRole.EMPLOYEE);
        SessionEntity session = sessionRepository.save(new SessionEntity(
                UUID.randomUUID(), user.getId(), tenantA.getId(), "a".repeat(64), "b".repeat(64),
                Instant.now(), Instant.now(), Instant.now().plusSeconds(3600)));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentPrincipal(user.getId(), user.getEmail(), session.getId(), tenantA.getId()), null, List.of()));

        assertThatThrownBy(() -> workspaceService.switchWorkspace(tenantB.getId(), "csrf-token"))
                .isInstanceOf(AppException.class);
    }

    private UserAccountEntity createUser(String email) {
        return userRepository.save(new UserAccountEntity(
                UUID.randomUUID(), email, "Test User", "hash", DomainEnums.UserStatus.ACTIVE,
                "Asia/Kolkata", Instant.now(), Instant.now()));
    }

    private TenantEntity createTenant(String slug) {
        String uniqueSlug = slug + "-" + UUID.randomUUID().toString().substring(0, 8);
        return tenantRepository.save(new TenantEntity(
                UUID.randomUUID(), uniqueSlug, uniqueSlug, "Asia/Kolkata", "en-IN",
                DomainEnums.TenantStatus.ACTIVE, Instant.now(), Instant.now()));
    }

    private void createMembership(UserAccountEntity user, TenantEntity tenant, DomainEnums.MembershipRole role) {
        membershipRepository.save(new MembershipEntity(
                UUID.randomUUID(), tenant.getId(), user.getId(), role, DomainEnums.MembershipStatus.ACTIVE,
                Instant.now(), Instant.now()));
    }
}
