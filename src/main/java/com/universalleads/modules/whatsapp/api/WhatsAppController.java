package com.universalleads.modules.whatsapp.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.AssignConversationRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.ConversationResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.CreateLeadResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.QuickReplyResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SaveSettingsRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SendMessageRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SendTemplateRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SettingsResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SimulateRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SimulateResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.TestConnectionResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UnreadCountResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpdateTagsRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpsertQuickReplyRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.WhatsAppMessageResponse;
import com.universalleads.modules.whatsapp.application.WhatsAppService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "WhatsApp", description = "Settings, inbox/conversations and sandbox simulation. Sandbox runs until Meta credentials are saved.")
@RestController
@RequestMapping("/api/v1/whatsapp")
@SecurityRequirement(name = "sessionCookie")
public class WhatsAppController {

    private final WhatsAppService whatsAppService;

    public WhatsAppController(WhatsAppService whatsAppService) {
        this.whatsAppService = whatsAppService;
    }

    @Operation(summary = "Get WhatsApp settings (token never returned, only masked metadata).")
    @GetMapping("/settings")
    public SettingsResponse getSettings() {
        return whatsAppService.getSettings();
    }

    @Operation(summary = "Save WhatsApp Cloud API settings.")
    @SecurityRequirement(name = "csrfToken")
    @PutMapping("/settings")
    public SettingsResponse saveSettings(@RequestBody SaveSettingsRequest request) {
        return whatsAppService.saveSettings(request);
    }

    @Operation(summary = "Test the Meta connection (or sandbox status).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/settings/test")
    public TestConnectionResponse testConnection() {
        return whatsAppService.testConnection();
    }

    @Operation(summary = "List conversations with search and All/Unread/Mine/Unassigned filter.")
    @GetMapping("/conversations")
    public PagedResponse<ConversationResponse> listConversations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String filter
    ) {
        return whatsAppService.listConversations(page, size, search, filter);
    }

    @Operation(summary = "Total unread count (sidebar badge).")
    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount() {
        return new UnreadCountResponse(whatsAppService.unreadCount());
    }

    @Operation(summary = "List messages in a conversation and mark it read.")
    @GetMapping("/conversations/{contactId}/messages")
    public List<WhatsAppMessageResponse> listMessages(@PathVariable UUID contactId) {
        return whatsAppService.listMessages(contactId);
    }

    @Operation(summary = "Send a free-text/media message (24-hour session rule enforced).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/conversations/{contactId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public WhatsAppMessageResponse sendMessage(@PathVariable UUID contactId,
                                               @Valid @RequestBody SendMessageRequest request) {
        return whatsAppService.sendMessage(contactId, request);
    }

    @Operation(summary = "Send an approved template message (allowed outside the 24-hour window).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/conversations/{contactId}/template")
    @ResponseStatus(HttpStatus.CREATED)
    public WhatsAppMessageResponse sendTemplate(@PathVariable UUID contactId,
                                                @Valid @RequestBody SendTemplateRequest request) {
        return whatsAppService.sendTemplate(contactId, request);
    }

    @Operation(summary = "Assign a conversation to an employee.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/conversations/{contactId}/assign")
    public ConversationResponse assign(@PathVariable UUID contactId,
                                       @Valid @RequestBody AssignConversationRequest request) {
        return whatsAppService.assignConversation(contactId, request);
    }

    @Operation(summary = "Replace conversation tags.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/conversations/{contactId}/tags")
    public ConversationResponse updateTags(@PathVariable UUID contactId,
                                           @Valid @RequestBody UpdateTagsRequest request) {
        return whatsAppService.updateTags(contactId, request);
    }

    @Operation(summary = "Create a lead from this chat (source WhatsApp, auto-assign rules apply).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/conversations/{contactId}/create-lead")
    public CreateLeadResponse createLead(@PathVariable UUID contactId) {
        return whatsAppService.createLeadFromChat(contactId);
    }

    @Operation(summary = "Sandbox: simulate an incoming WhatsApp message (works on localhost without Meta).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/simulate")
    @ResponseStatus(HttpStatus.CREATED)
    public SimulateResponse simulate(@Valid @RequestBody SimulateRequest request) {
        return whatsAppService.simulate(request);
    }

    @Operation(summary = "List quick replies.")
    @GetMapping("/quick-replies")
    public List<QuickReplyResponse> listQuickReplies() {
        return whatsAppService.listQuickReplies();
    }

    @Operation(summary = "Create a quick reply.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/quick-replies")
    @ResponseStatus(HttpStatus.CREATED)
    public QuickReplyResponse createQuickReply(@Valid @RequestBody UpsertQuickReplyRequest request) {
        return whatsAppService.createQuickReply(request);
    }

    @Operation(summary = "Delete a quick reply.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/quick-replies/{replyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuickReply(@PathVariable UUID replyId) {
        whatsAppService.deleteQuickReply(replyId);
    }
}
