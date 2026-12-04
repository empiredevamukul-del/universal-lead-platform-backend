package com.universalleads.modules.audit.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.audit.api.dto.AuditEventResponse;
import com.universalleads.modules.audit.application.AuditApplicationService;
import com.universalleads.modules.audit.domain.AuditEventEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Audit", description = "Append-only audit events for the active workspace.")
@RestController
@RequestMapping("/api/v1/audit-events")
@SecurityRequirement(name = "sessionCookie")
public class AuditController {

    private final AuditApplicationService auditApplicationService;

    public AuditController(AuditApplicationService auditApplicationService) {
        this.auditApplicationService = auditApplicationService;
    }

    @Operation(summary = "List audit events in the active workspace. Owner and administrator only.")
    @GetMapping
    public PagedResponse<AuditEventResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        var pageable = PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PagedResponse.from(auditApplicationService.listForActiveTenant(pageable), this::toResponse);
    }

    private AuditEventResponse toResponse(AuditEventEntity entity) {
        return new AuditEventResponse(
                entity.getId(), entity.getTenantId(), entity.getActorUserId(), entity.getAction(),
                entity.getEntityType(), entity.getEntityId(), entity.getCreatedAt());
    }
}
