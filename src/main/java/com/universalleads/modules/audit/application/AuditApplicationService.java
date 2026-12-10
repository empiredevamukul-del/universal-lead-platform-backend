package com.universalleads.modules.audit.application;

import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.audit.domain.AuditEventEntity;
import com.universalleads.modules.audit.infrastructure.AuditEventRepository;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditApplicationService implements AuditService {

    private final AuditEventRepository auditEventRepository;
    private final CurrentContext currentContext;
    private final AuthorizationService authorizationService;

    public AuditApplicationService(AuditEventRepository auditEventRepository,
                                   CurrentContext currentContext,
                                   AuthorizationService authorizationService) {
        this.auditEventRepository = auditEventRepository;
        this.currentContext = currentContext;
        this.authorizationService = authorizationService;
    }

    @Override
    @Transactional
    public void record(UUID tenantId, UUID actorUserId, String action, String entityType, UUID entityId,
                       Map<String, Object> before, Map<String, Object> after, UUID correlationId) {
        UUID resolvedCorrelation = correlationId != null ? correlationId : correlationOrNull();
        AuditEventEntity event = new AuditEventEntity(
                UUID.randomUUID(), tenantId, actorUserId, action, entityType, entityId,
                before == null ? Map.of() : Map.copyOf(before),
                after == null ? Map.of() : Map.copyOf(after),
                resolvedCorrelation, Instant.now());
        auditEventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public Page<AuditEventEntity> listForActiveTenant(Pageable pageable) {
        UUID userId = currentContext.requireUserId();
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(userId, tenantId, Permission.AUDIT_READ);
        return auditEventRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable);
    }

    private UUID correlationOrNull() {
        String value = com.universalleads.common.security.CorrelationContext.get();
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
