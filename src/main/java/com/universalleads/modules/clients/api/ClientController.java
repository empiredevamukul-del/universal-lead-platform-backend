package com.universalleads.modules.clients.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.clients.api.dto.ClientDtos.ClientResponse;
import com.universalleads.modules.clients.api.dto.ClientDtos.CreateClientRequest;
import com.universalleads.modules.clients.application.ClientService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Clients", description = "Converted leads as clients, tenant-scoped.")
@RestController
@RequestMapping("/api/v1/clients")
@SecurityRequirement(name = "sessionCookie")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @Operation(summary = "List clients with search and assignee filter.")
    @GetMapping
    public PagedResponse<ClientResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) List<UUID> assigneeIds
    ) {
        return clientService.list(page, size, search, assigneeIds);
    }

    @Operation(summary = "Get one client.")
    @GetMapping("/{clientId}")
    public ClientResponse get(@PathVariable UUID clientId) {
        return clientService.get(clientId);
    }

    @Operation(summary = "Add a client manually (no linked lead).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse create(@Valid @RequestBody CreateClientRequest request) {
        return clientService.create(request);
    }

    @Operation(summary = "Convert a lead to a client (sets Converted stage, creates client row, idempotent).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/from-lead/{leadId}")
    public ClientResponse convertLead(@PathVariable UUID leadId) {
        return clientService.convertLead(leadId);
    }
}
