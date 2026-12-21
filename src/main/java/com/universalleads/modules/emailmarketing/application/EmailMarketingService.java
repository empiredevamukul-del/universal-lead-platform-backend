package com.universalleads.modules.emailmarketing.application;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.ChangeEmailStatusRequest;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.EmailContactResponse;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.EmailCountsResponse;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.ImportEmailContactsRequest;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.ImportResult;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.UpsertEmailContactRequest;
import com.universalleads.modules.emailmarketing.domain.EmailContactEntity;
import com.universalleads.modules.emailmarketing.infrastructure.EmailContactRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class EmailMarketingService {

    private static final Set<String> STATUSES = Set.of(
            EmailContactEntity.STATUS_SUBSCRIBED,
            EmailContactEntity.STATUS_UNSUBSCRIBED,
            EmailContactEntity.STATUS_BOUNCED);

    private final EmailContactRepository contactRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final Clock clock;

    public EmailMarketingService(EmailContactRepository contactRepository,
                                 AuthorizationService authorizationService,
                                 CurrentContext currentContext,
                                 Clock clock) {
        this.contactRepository = contactRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PagedResponse<EmailContactResponse> list(int page, int size, String search,
                                                    List<String> statuses, List<String> lists,
                                                    List<String> campaigns, Instant dateFrom, Instant dateTo) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        var result = contactRepository.search(tenantId, search == null ? "" : search.trim(),
                statuses != null && !statuses.isEmpty(), statuses == null ? List.of() : statuses,
                lists != null && !lists.isEmpty(), lists == null ? List.of() : lists,
                campaigns != null && !campaigns.isEmpty(), campaigns == null ? List.of() : campaigns,
                fromOrEpoch(dateFrom), toOrMax(dateTo),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return PagedResponse.from(result, EmailMarketingService::toResponse);
    }

    @Transactional(readOnly = true)
    public EmailCountsResponse counts() {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        long subscribed = 0;
        long unsubscribed = 0;
        long bounced = 0;
        for (var row : contactRepository.countByStatus(tenantId)) {
            if (EmailContactEntity.STATUS_SUBSCRIBED.equals(row.getStatus())) {
                subscribed = row.getC();
            } else if (EmailContactEntity.STATUS_UNSUBSCRIBED.equals(row.getStatus())) {
                unsubscribed = row.getC();
            } else if (EmailContactEntity.STATUS_BOUNCED.equals(row.getStatus())) {
                bounced = row.getC();
            }
        }
        return new EmailCountsResponse(subscribed, unsubscribed, bounced);
    }

    @Transactional(readOnly = true)
    public List<String> listNames() {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        return contactRepository.findListNames(tenantId);
    }

    @Transactional(readOnly = true)
    public List<String> campaignNames() {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        return contactRepository.findCampaignNames(tenantId);
    }

    @Transactional
    public EmailContactResponse create(UpsertEmailContactRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        if (contactRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, request.email().trim())) {
            throw AppException.conflict("EMAIL_EXISTS", "A contact with this email already exists.");
        }
        Instant now = clock.instant();
        EmailContactEntity contact = contactRepository.save(new EmailContactEntity(
                UUID.randomUUID(), tenantId, request.name().trim(), request.email().trim(),
                trimmed(request.listName()), trimmed(request.campaignName()),
                normalizeStatus(request.status()), request.lastSentAt(),
                request.opens(), request.clicks(), now, now));
        return toResponse(contact);
    }

    @Transactional
    public EmailContactResponse update(UUID id, UpsertEmailContactRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        EmailContactEntity contact = owned(tenantId, id);
        contact.update(request.name().trim(), request.email().trim(), trimmed(request.listName()),
                trimmed(request.campaignName()), normalizeStatus(request.status()), request.lastSentAt(),
                request.opens(), request.clicks(), clock.instant());
        contactRepository.save(contact);
        return toResponse(contact);
    }

    @Transactional
    public EmailContactResponse changeStatus(UUID id, ChangeEmailStatusRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        EmailContactEntity contact = owned(tenantId, id);
        contact.changeStatus(normalizeStatus(request.status()), clock.instant());
        contactRepository.save(contact);
        return toResponse(contact);
    }

    @Transactional
    public void delete(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        contactRepository.delete(owned(tenantId, id));
    }

    @Transactional
    public ImportResult importContacts(ImportEmailContactsRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        Instant now = clock.instant();
        int created = 0;
        int skipped = 0;
        int failed = 0;
        for (var row : request.rows()) {
            try {
                if (contactRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, row.email().trim())) {
                    skipped++;
                    continue;
                }
                String name = row.name() == null || row.name().isBlank()
                        ? row.email().trim() : row.name().trim();
                contactRepository.save(new EmailContactEntity(UUID.randomUUID(), tenantId, name,
                        row.email().trim(), trimmed(row.listName()), trimmed(row.campaignName()),
                        normalizeStatus(row.status()), null, 0, 0, now, now));
                created++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        return new ImportResult(created, skipped, failed);
    }

    private EmailContactEntity owned(UUID tenantId, UUID id) {
        return contactRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("CONTACT_NOT_FOUND", "Contact is not available in this workspace."));
    }

    private static EmailContactResponse toResponse(EmailContactEntity c) {
        return new EmailContactResponse(c.getId(), c.getName(), c.getEmail(), c.getListName(), c.getCampaignName(),
                c.getStatus(), c.getLastSentAt(), c.getOpens(), c.getClicks(), c.getCreatedAt(), c.getUpdatedAt());
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return EmailContactEntity.STATUS_SUBSCRIBED;
        }
        String value = status.trim().toUpperCase().replace(' ', '_');
        if (!STATUSES.contains(value)) {
            throw AppException.badRequest("INVALID_STATUS", "Status must be Subscribed, Unsubscribed or Bounced.");
        }
        return value;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static Instant fromOrEpoch(Instant dateFrom) {
        return dateFrom == null ? LocalDate.of(1970, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant() : dateFrom;
    }

    private static Instant toOrMax(Instant dateTo) {
        return dateTo == null ? LocalDate.of(2100, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant() : dateTo;
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
