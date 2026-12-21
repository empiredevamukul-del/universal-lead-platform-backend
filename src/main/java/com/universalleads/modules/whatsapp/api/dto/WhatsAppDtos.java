package com.universalleads.modules.whatsapp.api.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class WhatsAppDtos {

    private WhatsAppDtos() {
    }

    public record SettingsResponse(
            String phoneNumberId, String wabaId, boolean tokenSet, String tokenLast4,
            boolean verifyTokenSet, boolean sandbox, String webhookPath
    ) {
    }

    public record SaveSettingsRequest(String phoneNumberId, String wabaId, String accessToken, String webhookVerifyToken) {
    }

    public record TestConnectionResponse(boolean sandbox, boolean ok, String message) {
    }

    public record ConversationResponse(
            UUID contactId, String phone, String displayName, UUID leadId, String leadName,
            String leadStageName, String leadStageType, String leadSourceName,
            UUID assignedUserId, String assignedName, boolean doNotContact, List<String> tags,
            String lastMessagePreview, Instant lastMessageAt, Instant lastCustomerMessageAt,
            int unreadCount, boolean within24h
    ) {
    }

    public record WhatsAppMessageResponse(
            UUID id, UUID contactId, String direction, String body, String mediaType, String mediaUrl,
            String mediaName, String status, String sendError, Instant createdAt
    ) {
    }

    public record SendMessageRequest(String body, String mediaType, String mediaUrl, String mediaName) {
    }

    public record SendTemplateRequest(@NotBlank String templateId, List<String> parameters) {
    }

    public record AssignConversationRequest(UUID assignedUserId) {
    }

    public record UpdateTagsRequest(List<String> tags) {
    }

    public record CreateLeadResponse(UUID contactId, UUID leadId) {
    }

    public record UnreadCountResponse(long count) {
    }

    public record SimulateRequest(@NotBlank String phone, @NotBlank String text, String name) {
    }

    public record SimulateResponse(UUID contactId, UUID leadId, UUID messageId) {
    }

    public record TemplateResponse(
            UUID id, String name, String category, String language, String body, String status,
            Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertTemplateRequest(
            @NotBlank String name, String category, String language, @NotBlank String body, String status
    ) {
    }

    public record AutomationResponse(
            UUID id, String name, String triggerType, JsonNode triggerConfig, JsonNode conditions,
            JsonNode actions, boolean active, int runsCount, Instant lastRunAt,
            Instant createdAt, Instant updatedAt
    ) {
    }

    public record UpsertAutomationRequest(
            @NotBlank String name, @NotBlank String triggerType, JsonNode triggerConfig,
            JsonNode conditions, JsonNode actions, Boolean active
    ) {
    }

    public record ToggleAutomationRequest(boolean active) {
    }

    public record AutomationRunResponse(
            UUID id, UUID automationId, String automationName, UUID leadId, UUID contactId,
            String triggerEvent, String status, String error, Instant startedAt, Instant finishedAt
    ) {
    }

    public record QuickReplyResponse(UUID id, String title, String text) {
    }

    public record UpsertQuickReplyRequest(@NotBlank String title, @NotBlank String text) {
    }
}
