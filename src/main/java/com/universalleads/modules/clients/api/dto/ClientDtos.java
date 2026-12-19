package com.universalleads.modules.clients.api.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.UUID;

public final class ClientDtos {

    private ClientDtos() {
    }

    public record ClientResponse(
            UUID id,
            UUID leadId,
            String name,
            String email,
            String phone,
            String company,
            String service,
            UUID assignedUserId,
            String assignedName,
            String status,
            Instant convertedAt,
            Instant createdAt
    ) {
    }

    public record CreateClientRequest(
            @NotBlank String name,
            String email,
            String phone,
            String company,
            String service,
            UUID assignedUserId
    ) {
    }
}
