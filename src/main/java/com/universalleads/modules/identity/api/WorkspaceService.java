package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.CreateWorkspaceRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.WorkspaceSummary;

import java.util.List;

public interface WorkspaceService {

    List<WorkspaceSummary> listWorkspaces();

    WorkspaceSummary createWorkspace(CreateWorkspaceRequest request);

    LoginResult switchWorkspace(java.util.UUID tenantId, String csrfToken);
}
