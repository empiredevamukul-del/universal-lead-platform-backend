package com.universalleads.modules.visitingcards.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import com.universalleads.modules.visitingcards.api.dto.VisitingCardDtos.UpsertVisitingCardRequest;
import com.universalleads.modules.visitingcards.api.dto.VisitingCardDtos.VisitingCardResponse;
import com.universalleads.modules.visitingcards.domain.VisitingCardEntity;
import com.universalleads.modules.visitingcards.infrastructure.VisitingCardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class VisitingCardService {

    private static final Set<String> COMPANIES = Set.of("Ofin Legal", "Ofin Global");
    private static final Set<String> THEMES = Set.of("classic", "modern", "minimal");

    private final VisitingCardRepository cardRepository;
    private final UserAccountRepository userRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final Clock clock;

    public VisitingCardService(VisitingCardRepository cardRepository,
                               UserAccountRepository userRepository,
                               AuthorizationService authorizationService,
                               CurrentContext currentContext,
                               Clock clock) {
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<VisitingCardResponse> list() {
        UUID tenantId = requirePermission(Permission.WORKSPACE_READ);
        return cardRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .map(VisitingCardService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public VisitingCardResponse get(UUID id) {
        UUID tenantId = requirePermission(Permission.WORKSPACE_READ);
        return toResponse(owned(tenantId, id));
    }

    @Transactional
    public VisitingCardResponse create(UpsertVisitingCardRequest request) {
        UUID tenantId = requirePermission(Permission.WORKSPACE_UPDATE);
        var now = clock.instant();
        String name = request.name().trim();
        String slug = uniqueSlug(name);
        VisitingCardEntity card = cardRepository.save(new VisitingCardEntity(
                UUID.randomUUID(), tenantId, request.userId(), slug, name, trimmed(request.designation()),
                normalizeCompany(request.company()), trimmed(request.phone()), trimmed(request.whatsappNumber()),
                trimmed(request.email()), trimmed(request.website()), trimmed(request.officeAddress()),
                trimmed(request.linkedinUrl()), trimmed(request.photoData()), normalizeTheme(request.theme()),
                request.active() == null || request.active(), now, now));
        return toResponse(card);
    }

    @Transactional
    public VisitingCardResponse update(UUID id, UpsertVisitingCardRequest request) {
        UUID tenantId = requirePermission(Permission.WORKSPACE_UPDATE);
        VisitingCardEntity card = owned(tenantId, id);
        boolean active = request.active() == null ? card.isActive() : request.active();
        card.update(request.userId(), request.name().trim(), trimmed(request.designation()),
                normalizeCompany(request.company()), trimmed(request.phone()), trimmed(request.whatsappNumber()),
                trimmed(request.email()), trimmed(request.website()), trimmed(request.officeAddress()),
                trimmed(request.linkedinUrl()), trimmed(request.photoData()), normalizeTheme(request.theme()),
                active, clock.instant());
        cardRepository.save(card);
        return toResponse(card);
    }

    @Transactional
    public VisitingCardResponse setActive(UUID id, boolean active) {
        UUID tenantId = requirePermission(Permission.WORKSPACE_UPDATE);
        VisitingCardEntity card = owned(tenantId, id);
        card.setActive(active, clock.instant());
        cardRepository.save(card);
        return toResponse(card);
    }

    @Transactional
    public void delete(UUID id) {
        UUID tenantId = requirePermission(Permission.WORKSPACE_UPDATE);
        cardRepository.delete(owned(tenantId, id));
    }

    @Transactional(readOnly = true)
    public VisitingCardResponse getPublicBySlug(String slug) {
        VisitingCardEntity card = cardRepository.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> AppException.notFound("CARD_NOT_FOUND", "Card is not available."));
        return toResponse(card);
    }

    private VisitingCardEntity owned(UUID tenantId, UUID id) {
        return cardRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("CARD_NOT_FOUND", "Card is not available in this workspace."));
    }

    private String uniqueSlug(String name) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (base.isBlank()) base = "card";
        String slug = base;
        int suffix = 2;
        while (cardRepository.existsBySlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private static VisitingCardResponse toResponse(VisitingCardEntity c) {
        return new VisitingCardResponse(c.getId(), c.getUserId(), c.getSlug(), c.getName(), c.getDesignation(),
                c.getCompany(), c.getPhone(), c.getWhatsappNumber(), c.getEmail(), c.getWebsite(),
                c.getOfficeAddress(), c.getLinkedinUrl(), c.getPhotoData(), c.getTheme(), c.isActive(),
                c.getCreatedAt(), c.getUpdatedAt());
    }

    private static String normalizeCompany(String company) {
        String value = company == null ? "" : company.trim();
        if (!COMPANIES.contains(value)) {
            throw AppException.badRequest("INVALID_COMPANY", "Company must be Ofin Legal or Ofin Global.");
        }
        return value;
    }

    private static String normalizeTheme(String theme) {
        if (theme == null || theme.isBlank()) return "classic";
        String value = theme.trim().toLowerCase(Locale.ROOT);
        if (!THEMES.contains(value)) {
            throw AppException.badRequest("INVALID_THEME", "Theme must be classic, modern or minimal.");
        }
        return value;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
