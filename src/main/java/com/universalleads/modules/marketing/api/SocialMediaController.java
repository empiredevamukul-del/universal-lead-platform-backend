package com.universalleads.modules.marketing.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.KnowledgeEntryResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.SocialPostResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.UpsertKnowledgeEntryRequest;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.UpsertSocialPostRequest;
import com.universalleads.modules.marketing.application.MarketingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@Tag(name = "Social Media Marketing", description = "Instagram posts/reels tracking and knowledge base (manual entry; Instagram API TODO in MarketingService).")
@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "sessionCookie")
public class SocialMediaController {

    private final MarketingService marketingService;

    public SocialMediaController(MarketingService marketingService) {
        this.marketingService = marketingService;
    }

    @Operation(summary = "List social posts/reels.")
    @GetMapping("/social-posts")
    public PagedResponse<SocialPostResponse> listPosts(
            @RequestParam(required = false) String postType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return marketingService.listPosts(postType, dateFrom, dateTo, page, size);
    }

    @Operation(summary = "Add a post/reel entry.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/social-posts")
    @ResponseStatus(HttpStatus.CREATED)
    public SocialPostResponse createPost(@Valid @RequestBody UpsertSocialPostRequest request) {
        return marketingService.createPost(request);
    }

    @Operation(summary = "Edit a post/reel entry.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/social-posts/{postId}")
    public SocialPostResponse updatePost(@PathVariable UUID postId,
                                         @Valid @RequestBody UpsertSocialPostRequest request) {
        return marketingService.updatePost(postId, request);
    }

    @Operation(summary = "Delete a post/reel entry.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/social-posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(@PathVariable UUID postId) {
        marketingService.deletePost(postId);
    }

    @Operation(summary = "List knowledge base entries.")
    @GetMapping("/knowledge-entries")
    public PagedResponse<KnowledgeEntryResponse> listKnowledge(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return marketingService.listKnowledge(search, page, size);
    }

    @Operation(summary = "Create a knowledge base entry.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/knowledge-entries")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeEntryResponse createKnowledge(@Valid @RequestBody UpsertKnowledgeEntryRequest request) {
        return marketingService.createKnowledge(request);
    }

    @Operation(summary = "Edit a knowledge base entry.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/knowledge-entries/{entryId}")
    public KnowledgeEntryResponse updateKnowledge(@PathVariable UUID entryId,
                                                  @Valid @RequestBody UpsertKnowledgeEntryRequest request) {
        return marketingService.updateKnowledge(entryId, request);
    }

    @Operation(summary = "Delete a knowledge base entry.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/knowledge-entries/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteKnowledge(@PathVariable UUID entryId) {
        marketingService.deleteKnowledge(entryId);
    }
}
