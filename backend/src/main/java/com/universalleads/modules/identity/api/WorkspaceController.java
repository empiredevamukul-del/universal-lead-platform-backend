package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.CreateWorkspaceRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.SessionResponse;
import com.universalleads.modules.identity.api.dto.WorkspaceSummary;
import com.universalleads.modules.identity.application.SessionCookieService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Workspaces", description = "Tenant/workspace creation and authenticated workspace switching.")
@RestController
@RequestMapping("/api/v1/workspaces")
@SecurityRequirement(name = "sessionCookie")
public class WorkspaceController {

    private final WorkspaceService workspaceService;
    private final SessionCookieService sessionCookieService;

    public WorkspaceController(WorkspaceService workspaceService, SessionCookieService sessionCookieService) {
        this.workspaceService = workspaceService;
        this.sessionCookieService = sessionCookieService;
    }

    @Operation(summary = "List workspaces the authenticated user belongs to.")
    @GetMapping
    public List<WorkspaceSummary> list() {
        return workspaceService.listWorkspaces();
    }

    @Operation(summary = "Create a workspace; the creator becomes its owner.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkspaceSummary create(@Valid @RequestBody CreateWorkspaceRequest request) {
        return workspaceService.createWorkspace(request);
    }

    @Operation(summary = "Switch the server-side active workspace; membership is revalidated and the session is rotated.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{tenantId}/switch")
    public SessionResponse switchWorkspace(@PathVariable UUID tenantId,
                                           CsrfToken csrfToken,
                                           HttpServletResponse response) {
        LoginResult result = workspaceService.switchWorkspace(tenantId, csrfToken.getToken());
        sessionCookieService.write(response, result.rawToken());
        return result.session();
    }
}
