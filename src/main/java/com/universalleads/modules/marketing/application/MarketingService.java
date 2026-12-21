package com.universalleads.modules.marketing.application;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.KnowledgeEntryResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.MarketingEntryResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.SocialPostResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.UpsertKnowledgeEntryRequest;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.UpsertMarketingEntryRequest;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.UpsertSocialPostRequest;
import com.universalleads.modules.marketing.domain.KnowledgeEntryEntity;
import com.universalleads.modules.marketing.domain.MarketingEntryEntity;
import com.universalleads.modules.marketing.domain.SocialPostEntity;
import com.universalleads.modules.marketing.infrastructure.KnowledgeEntryRepository;
import com.universalleads.modules.marketing.infrastructure.MarketingEntryRepository;
import com.universalleads.modules.marketing.infrastructure.SocialPostRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class MarketingService {

    // TODO: Connect Meta / LinkedIn / Google Ads reporting APIs here.
    // Entries are manual today; a sync job can upsert rows into marketing_entries
    // (channel + entry_date + campaign_name) instead of the manual create endpoint.
    // TODO: Connect the Instagram Graph API here for social_posts sync
    // (insights: impressions, reach, likes, comments, shares, saves, messages).

    private static final Set<String> CHANNELS = Set.of("META", "LINKEDIN", "GOOGLE_ADS");
    private static final Set<String> POST_TYPES = Set.of("POST", "REEL");

    private final MarketingEntryRepository marketingRepository;
    private final SocialPostRepository socialPostRepository;
    private final KnowledgeEntryRepository knowledgeRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final Clock clock;

    public MarketingService(MarketingEntryRepository marketingRepository,
                            SocialPostRepository socialPostRepository,
                            KnowledgeEntryRepository knowledgeRepository,
                            AuthorizationService authorizationService,
                            CurrentContext currentContext,
                            Clock clock) {
        this.marketingRepository = marketingRepository;
        this.socialPostRepository = socialPostRepository;
        this.knowledgeRepository = knowledgeRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.clock = clock;
    }

    // ---- Performance marketing entries ----

    @Transactional(readOnly = true)
    public PagedResponse<MarketingEntryResponse> listEntries(String channel, String campaign,
                                                             LocalDate dateFrom, LocalDate dateTo,
                                                             int page, int size) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        var result = marketingRepository.search(tenantId, normalizeChannel(channel),
                campaign == null ? "" : campaign.trim(), fromOrMin(dateFrom), toOrMax(dateTo),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 200))));
        return PagedResponse.from(result, MarketingService::toEntryResponse);
    }

    @Transactional(readOnly = true)
    public List<String> listCampaigns(String channel) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        return marketingRepository.findCampaignNames(tenantId, normalizeChannel(channel));
    }

    @Transactional
    public MarketingEntryResponse createEntry(String channel, UpsertMarketingEntryRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        Instant now = clock.instant();
        MarketingEntryEntity entry = marketingRepository.save(new MarketingEntryEntity(
                UUID.randomUUID(), tenantId, normalizeChannel(channel), request.entryDate(),
                request.campaignName().trim(), request.dailyBudget(), request.dailySpend(),
                request.impressions(), request.clicks(), request.leads(), trimmed(request.remark()), now, now));
        return toEntryResponse(entry);
    }

    @Transactional
    public MarketingEntryResponse updateEntry(UUID id, UpsertMarketingEntryRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        MarketingEntryEntity entry = ownedEntry(tenantId, id);
        entry.update(request.entryDate(), request.campaignName().trim(), request.dailyBudget(),
                request.dailySpend(), request.impressions(), request.clicks(), request.leads(),
                trimmed(request.remark()), clock.instant());
        marketingRepository.save(entry);
        return toEntryResponse(entry);
    }

    @Transactional
    public void deleteEntry(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        marketingRepository.delete(ownedEntry(tenantId, id));
    }

    // ---- Social posts / reels ----

    @Transactional(readOnly = true)
    public PagedResponse<SocialPostResponse> listPosts(String postType, LocalDate dateFrom, LocalDate dateTo,
                                                       int page, int size) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        boolean typeActive = postType != null && !postType.isBlank();
        var result = socialPostRepository.search(tenantId, typeActive,
                typeActive ? normalizePostType(postType) : "POST", fromOrMin(dateFrom), toOrMax(dateTo),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 200))));
        return PagedResponse.from(result, MarketingService::toPostResponse);
    }

    @Transactional
    public SocialPostResponse createPost(UpsertSocialPostRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        Instant now = clock.instant();
        SocialPostEntity post = socialPostRepository.save(new SocialPostEntity(
                UUID.randomUUID(), tenantId, request.entryDate(), normalizePostType(request.postType()),
                request.title().trim(), trimmed(request.link()), request.impressions(), request.reach(),
                request.likes(), request.comments(), request.shares(), request.saves(),
                request.messagesReceived(), trimmed(request.remark()), now, now));
        return toPostResponse(post);
    }

    @Transactional
    public SocialPostResponse updatePost(UUID id, UpsertSocialPostRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        SocialPostEntity post = ownedPost(tenantId, id);
        post.update(request.entryDate(), normalizePostType(request.postType()), request.title().trim(),
                trimmed(request.link()), request.impressions(), request.reach(), request.likes(),
                request.comments(), request.shares(), request.saves(), request.messagesReceived(),
                trimmed(request.remark()), clock.instant());
        socialPostRepository.save(post);
        return toPostResponse(post);
    }

    @Transactional
    public void deletePost(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        socialPostRepository.delete(ownedPost(tenantId, id));
    }

    // ---- Knowledge base ----

    @Transactional(readOnly = true)
    public PagedResponse<KnowledgeEntryResponse> listKnowledge(String search, int page, int size) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        var result = knowledgeRepository.search(tenantId, search == null ? "" : search.trim(),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 200))));
        return PagedResponse.from(result, MarketingService::toKnowledgeResponse);
    }

    @Transactional
    public KnowledgeEntryResponse createKnowledge(UpsertKnowledgeEntryRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        Instant now = clock.instant();
        KnowledgeEntryEntity entry = knowledgeRepository.save(new KnowledgeEntryEntity(
                UUID.randomUUID(), tenantId, request.title().trim(), trimmed(request.category()),
                request.content() == null ? "" : request.content(), trimmed(request.link()), now, now));
        return toKnowledgeResponse(entry);
    }

    @Transactional
    public KnowledgeEntryResponse updateKnowledge(UUID id, UpsertKnowledgeEntryRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        KnowledgeEntryEntity entry = ownedKnowledge(tenantId, id);
        entry.update(request.title().trim(), trimmed(request.category()),
                request.content() == null ? "" : request.content(), trimmed(request.link()), clock.instant());
        knowledgeRepository.save(entry);
        return toKnowledgeResponse(entry);
    }

    @Transactional
    public void deleteKnowledge(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        knowledgeRepository.delete(ownedKnowledge(tenantId, id));
    }

    private MarketingEntryEntity ownedEntry(UUID tenantId, UUID id) {
        return marketingRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("ENTRY_NOT_FOUND", "Entry is not available in this workspace."));
    }

    private SocialPostEntity ownedPost(UUID tenantId, UUID id) {
        return socialPostRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("POST_NOT_FOUND", "Post is not available in this workspace."));
    }

    private KnowledgeEntryEntity ownedKnowledge(UUID tenantId, UUID id) {
        return knowledgeRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("KNOWLEDGE_NOT_FOUND", "Entry is not available in this workspace."));
    }

    private static MarketingEntryResponse toEntryResponse(MarketingEntryEntity e) {
        return new MarketingEntryResponse(e.getId(), e.getChannel(), e.getEntryDate(), e.getCampaignName(),
                e.getDailyBudget(), e.getDailySpend(), e.getImpressions(), e.getClicks(), e.getLeads(),
                e.getRemark(), e.getCreatedAt(), e.getUpdatedAt());
    }

    private static SocialPostResponse toPostResponse(SocialPostEntity p) {
        return new SocialPostResponse(p.getId(), p.getEntryDate(), p.getPostType(), p.getTitle(), p.getLink(),
                p.getImpressions(), p.getReach(), p.getLikes(), p.getComments(), p.getShares(), p.getSaves(),
                p.getMessagesReceived(), p.getRemark(), p.getCreatedAt(), p.getUpdatedAt());
    }

    private static KnowledgeEntryResponse toKnowledgeResponse(KnowledgeEntryEntity k) {
        return new KnowledgeEntryResponse(k.getId(), k.getTitle(), k.getCategory(), k.getContent(), k.getLink(),
                k.getCreatedAt(), k.getUpdatedAt());
    }

    private static String normalizeChannel(String channel) {
        String value = channel == null ? "" : channel.trim().toUpperCase();
        if (!CHANNELS.contains(value)) {
            throw AppException.badRequest("INVALID_CHANNEL", "Channel must be META, LINKEDIN or GOOGLE_ADS.");
        }
        return value;
    }

    private static String normalizePostType(String postType) {
        String value = postType == null ? "" : postType.trim().toUpperCase();
        if (!POST_TYPES.contains(value)) {
            throw AppException.badRequest("INVALID_POST_TYPE", "Type must be POST or REEL.");
        }
        return value;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static LocalDate fromOrMin(LocalDate dateFrom) {
        return dateFrom == null ? LocalDate.of(1970, 1, 1) : dateFrom;
    }

    private static LocalDate toOrMax(LocalDate dateTo) {
        return dateTo == null ? LocalDate.of(2100, 1, 1) : dateTo;
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
