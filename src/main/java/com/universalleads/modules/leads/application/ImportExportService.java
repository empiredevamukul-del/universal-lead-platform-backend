package com.universalleads.modules.leads.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.dto.ExportJobResponse;
import com.universalleads.modules.leads.api.dto.ExportLeadsRequest;
import com.universalleads.modules.leads.api.dto.ImportAssignRequest;
import com.universalleads.modules.leads.api.dto.ImportCommitRequest;
import com.universalleads.modules.leads.api.dto.ImportCommitResponse;
import com.universalleads.modules.leads.api.dto.ImportReviewResponse;
import com.universalleads.modules.leads.domain.CampaignEntity;
import com.universalleads.modules.leads.domain.ExportJobEntity;
import com.universalleads.modules.leads.domain.ImportBatchEntity;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.CampaignRepository;
import com.universalleads.modules.leads.infrastructure.ExportJobRepository;
import com.universalleads.modules.leads.infrastructure.ImportBatchRepository;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
public class ImportExportService {

    private static final Logger log = LoggerFactory.getLogger(ImportExportService.class);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 10_000;
    private static final int MAX_SYNC_EXPORT_ROWS = 10_000;
    private static final UUID NIL_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final List<String> TEMPLATE_HEADERS = List.of(
            "Name", "Mobile Number", "Email", "Lead Source", "Company", "Campaign", "Assigned To");
    private static final List<String> EXPORT_HEADERS = List.of(
            "Lead Name", "Mobile Number", "Email", "Company", "Source", "Campaign", "Status",
            "Priority", "Assigned To", "Next Follow-up", "Created At");
    private static final DateTimeFormatter EXPORT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy h:mm a", Locale.ENGLISH).withZone(IST);

    public record ExportOutcome(byte[] bytes, String fileName, ExportJobResponse job) {
    }

    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final LeadSourceRepository sourceRepository;
    private final CampaignRepository campaignRepository;
    private final ImportBatchRepository importBatchRepository;
    private final ExportJobRepository exportJobRepository;
    private final MembershipLookup membershipLookup;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final AssignmentService assignmentService;
    private final SourceCampaignService sourceCampaignService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ImportExportService(LeadRepository leadRepository,
                               LeadActivityRepository activityRepository,
                               PipelineRepository pipelineRepository,
                               PipelineStageRepository stageRepository,
                               LeadSourceRepository sourceRepository,
                               CampaignRepository campaignRepository,
                               ImportBatchRepository importBatchRepository,
                               ExportJobRepository exportJobRepository,
                               MembershipLookup membershipLookup,
                               AuthorizationService authorizationService,
                               CurrentContext currentContext,
                               AuditService auditService,
                               AssignmentService assignmentService,
                               SourceCampaignService sourceCampaignService,
                               ObjectMapper objectMapper,
                               Clock clock) {
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.sourceRepository = sourceRepository;
        this.campaignRepository = campaignRepository;
        this.importBatchRepository = importBatchRepository;
        this.exportJobRepository = exportJobRepository;
        this.membershipLookup = membershipLookup;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.assignmentService = assignmentService;
        this.sourceCampaignService = sourceCampaignService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    // ---------- Template (FR-11, Appendix A) ----------

    public byte[] template() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet leads = workbook.createSheet("Leads");
            Row header = leads.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.size(); i++) {
                header.createCell(i).setCellValue(TEMPLATE_HEADERS.get(i));
                leads.setColumnWidth(i, 22 * 256);
            }
            Row example = leads.createRow(1);
            List<String> exampleValues = List.of(
                    "Rahul Patel", "9820012345", "rahul@example.com", "Facebook Ads",
                    "Acme Enterprises", "Spring Campaign", "rahul.sharma@company.com");
            for (int i = 0; i < exampleValues.size(); i++) {
                example.createCell(i).setCellValue(exampleValues.get(i));
            }
            leads.createFreezePane(0, 1);

            Sheet instructions = workbook.createSheet("Instructions");
            instructions.setColumnWidth(0, 28 * 256);
            instructions.setColumnWidth(1, 90 * 256);
            String[][] notes = {
                    {"Name", "Required. Text, up to 150 characters."},
                    {"Mobile Number", "Phone or Email is required (at least one). Spaces and dashes are removed; +91 is added if missing."},
                    {"Email", "Phone or Email is required (at least one). Enter a valid email address."},
                    {"Lead Source", "Required. Must match a Lead Source in the master list (not case sensitive), e.g. Facebook Ads, WhatsApp, Website."},
                    {"Company", "Optional."},
                    {"Campaign", "Optional. Leave blank if not applicable."},
                    {"Assigned To", "Optional. Employee email. If blank, the owner is decided in the Assign step of the import wizard."},
                    {"Limits", "Maximum 5 MB and 10,000 rows per file."},
            };
            int rowIndex = 0;
            for (String[] note : notes) {
                Row row = instructions.createRow(rowIndex++);
                row.createCell(0).setCellValue(note[0]);
                row.createCell(1).setCellValue(note[1]);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to build import template.", ex);
        }
    }

    // ---------- Bulk import (FR-10..FR-17) ----------

    @Transactional
    public ImportReviewResponse upload(MultipartFile file) {
        UUID tenantId = requirePermission(Permission.IMPORT_LEADS);
        UUID actorId = currentContext.requireUserId();
        if (file == null || file.isEmpty()) {
            throw AppException.badRequest("IMPORT_FILE_EMPTY", "Choose an Excel or CSV file to import.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw AppException.badRequest("IMPORT_FILE_TOO_LARGE", "Import file exceeds the 5 MB limit.");
        }
        String fileName = file.getOriginalFilename() == null ? "import.xlsx" : file.getOriginalFilename();
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        boolean csv = lowerName.endsWith(".csv");
        if (!csv && !lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw AppException.badRequest("IMPORT_FILE_TYPE", "Only .xlsx, .xls and .csv files are accepted.");
        }
        List<Map<String, String>> parsed;
        try {
            parsed = csv ? parseCsv(new String(file.getBytes(), StandardCharsets.UTF_8))
                    : parseExcel(file);
        } catch (IOException ex) {
            throw AppException.badRequest("IMPORT_FILE_UNREADABLE", "The file could not be read. Use the download template format.");
        }
        if (parsed.size() > MAX_IMPORT_ROWS) {
            throw AppException.badRequest("IMPORT_TOO_MANY_ROWS", "Import file exceeds the 10,000-row limit.");
        }

        Map<String, MembershipLookup.MemberInfo> membersByEmail = new HashMap<>();
        List<MembershipLookup.MemberInfo> members = membershipLookup.activeMembers(tenantId);
        if (members != null) {
            for (MembershipLookup.MemberInfo member : members) {
                membersByEmail.put(member.email().toLowerCase(Locale.ROOT), member);
            }
        }

        List<Map<String, Object>> staged = new ArrayList<>();
        Map<String, Integer> seenPhones = new HashMap<>();
        Map<String, Integer> seenEmails = new HashMap<>();
        int errorCount = 0;
        int duplicateCount = 0;
        int validCount = 0;
        for (Map<String, String> values : parsed) {
            int rowNumber = Integer.parseInt(values.getOrDefault("_rowNumber", "0"));
            List<String> errors = new ArrayList<>();
            String name = trim(values.get("name"));
            if (name == null) {
                errors.add("Name is mandatory.");
            } else if (name.length() > 150) {
                errors.add("Name exceeds 150 characters.");
            }
            String sourceRaw = trim(values.get("lead source"));
            UUID sourceId = null;
            if (sourceRaw == null) {
                errors.add("Lead Source is mandatory.");
            } else {
                var source = sourceCampaignService.findSourceByName(tenantId, sourceRaw);
                if (source.isEmpty()) {
                    errors.add("Unknown Lead Source '" + sourceRaw + "'. Create it under Lead Sources, then re-upload.");
                } else if (!source.get().isActive()) {
                    errors.add("Lead Source '" + sourceRaw + "' is inactive.");
                } else {
                    sourceId = source.get().getId();
                }
            }
            String phoneRaw = trim(values.get("mobile number"));
            if (phoneRaw == null) {
                phoneRaw = trim(values.get("phone"));
            }
            String emailRaw = trim(values.get("email"));
            String phone = null;
            if (phoneRaw != null) {
                var normalized = PhoneNormalizer.normalize(phoneRaw);
                if (normalized.isEmpty()) {
                    errors.add("Invalid Mobile Number '" + phoneRaw + "'.");
                } else {
                    phone = normalized.get();
                }
            }
            String email = emailRaw == null ? null : PhoneNormalizer.normalizeEmail(emailRaw);
            if (email != null && !PhoneNormalizer.isValidEmail(email)) {
                errors.add("Invalid Email '" + emailRaw + "'.");
                email = null;
            }
            if (phone == null && email == null && phoneRaw == null && emailRaw == null) {
                errors.add("At least one of Mobile Number or Email is mandatory.");
            }
            String assignedToRaw = trim(values.get("assigned to"));
            if (assignedToRaw != null && !membersByEmail.containsKey(assignedToRaw.toLowerCase(Locale.ROOT))) {
                errors.add("Assigned To user not found: " + assignedToRaw);
            }

            UUID duplicateLeadId = null;
            String duplicateLeadName = null;
            String duplicateKind = null;
            if (phone != null || email != null) {
                var existing = phone != null
                        ? leadRepository.findByTenantIdAndStatusAndPhone(tenantId, "ACTIVE", phone)
                        : leadRepository.findByTenantIdAndStatusAndEmailIgnoreCase(tenantId, "ACTIVE", email);
                if (existing.isEmpty() && phone != null && email != null) {
                    existing = leadRepository.findByTenantIdAndStatusAndEmailIgnoreCase(tenantId, "ACTIVE", email);
                }
                if (existing.isPresent()) {
                    duplicateLeadId = existing.get().getId();
                    duplicateLeadName = existing.get().getName();
                    duplicateKind = "EXISTING";
                } else if (phone != null && seenPhones.containsKey(phone)) {
                    duplicateKind = "FILE";
                    duplicateLeadName = "Row " + seenPhones.get(phone);
                } else if (email != null && seenEmails.containsKey(email)) {
                    duplicateKind = "FILE";
                    duplicateLeadName = "Row " + seenEmails.get(email);
                }
            }
            if (phone != null) {
                seenPhones.putIfAbsent(phone, rowNumber);
            }
            if (email != null) {
                seenEmails.putIfAbsent(email, rowNumber);
            }

            if (errors.isEmpty()) {
                validCount++;
            } else {
                errorCount++;
            }
            if (duplicateKind != null) {
                duplicateCount++;
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("rowNumber", rowNumber);
            row.put("name", name);
            row.put("phone", phone);
            row.put("email", email);
            row.put("company", trim(values.get("company")));
            row.put("sourceName", sourceRaw);
            row.put("sourceId", sourceId == null ? null : sourceId.toString());
            row.put("campaign", trim(values.get("campaign")));
            row.put("assignedToEmail", assignedToRaw);
            row.put("errors", errors);
            row.put("duplicateLeadId", duplicateLeadId == null ? null : duplicateLeadId.toString());
            row.put("duplicateLeadName", duplicateLeadName);
            row.put("duplicateKind", duplicateKind);
            staged.add(row);
        }

        String payload;
        try {
            payload = objectMapper.writeValueAsString(staged);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to stage import rows.", ex);
        }
        Instant now = clock.instant();
        ImportBatchEntity batch = importBatchRepository.save(new ImportBatchEntity(
                UUID.randomUUID(), tenantId, fileName, actorId, "UPLOADED",
                staged.size(), validCount, errorCount, duplicateCount, payload, now, now));
        auditService.record(tenantId, actorId, "LEADS_IMPORT_UPLOADED", "IMPORT_BATCH", batch.getId(), null,
                Map.of("fileName", fileName, "total", staged.size(), "valid", validCount,
                        "errors", errorCount, "duplicates", duplicateCount), null);
        return reviewResponse(batch, staged);
    }

    @Transactional
    public ImportReviewResponse assign(UUID batchId, ImportAssignRequest request) {
        UUID tenantId = requirePermission(Permission.IMPORT_LEADS);
        ImportBatchEntity batch = batch(tenantId, batchId);
        validateAssignMode(tenantId, request);
        try {
            batch.setAssignSettings(objectMapper.writeValueAsString(Map.of(
                    "mode", request.mode(),
                    "employeeIds", request.employeeIds() == null ? List.of() : request.employeeIds())), clock.instant());
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to save assignment choice.", ex);
        }
        saveBatch(batch);
        return reviewResponse(batch, readStaged(batch));
    }

    @Transactional
    public ImportCommitResponse commit(UUID batchId, ImportCommitRequest request) {
        UUID tenantId = requirePermission(Permission.IMPORT_LEADS);
        UUID actorId = currentContext.requireUserId();
        ImportBatchEntity batch = batch(tenantId, batchId);
        if (!"UPLOADED".equals(batch.getStatus())) {
            throw AppException.conflict("IMPORT_ALREADY_PROCESSED", "This import batch has already been processed.");
        }
        Map<Integer, String> decisions = new HashMap<>();
        if (request != null && request.duplicateDecisions() != null) {
            request.duplicateDecisions().forEach((key, value) -> {
                try {
                    decisions.put(Integer.parseInt(key), value == null ? "SKIP" : value.toUpperCase(Locale.ROOT));
                } catch (NumberFormatException ignored) {
                    // Frontend always sends numeric row numbers.
                }
            });
        }
        if (decisions.values().stream().anyMatch("IMPORT_ANYWAY"::equals)) {
            authorizationService.requirePermission(actorId, tenantId, Permission.PIPELINE_CONFIGURE);
        }

        String mode = "UNASSIGNED";
        List<UUID> employeeIds = List.of();
        if (batch.getAssignMode() != null && !batch.getAssignMode().isBlank()) {
            try {
                Map<String, Object> settings = objectMapper.readValue(batch.getAssignMode(),
                        new TypeReference<Map<String, Object>>() {
                        });
                mode = String.valueOf(settings.getOrDefault("mode", "UNASSIGNED"));
                Object ids = settings.get("employeeIds");
                if (ids instanceof List<?> list) {
                    employeeIds = list.stream().map(v -> UUID.fromString(String.valueOf(v))).toList();
                }
            } catch (IOException ex) {
                throw AppException.badRequest("IMPORT_ASSIGN_INVALID", "The assignment choice for this batch is invalid.");
            }
        }
        if ("ROUND_ROBIN".equals(mode) && employeeIds.isEmpty()) {
            throw AppException.badRequest("IMPORT_POOL_REQUIRED", "Select at least one employee for round robin assignment.");
        }
        if ("SINGLE".equals(mode) && employeeIds.isEmpty()) {
            throw AppException.badRequest("IMPORT_ASSIGNEE_REQUIRED", "Select an employee for single-owner assignment.");
        }

        PipelineEntity pipeline = pipelineRepository.findByTenantIdOrderByCreatedAtAsc(tenantId).stream()
                .filter(p -> "ACTIVE".equals(p.getStatus()))
                .findFirst()
                .orElseThrow(() -> AppException.unprocessable("NO_PIPELINE", "Create a pipeline before importing leads."));
        PipelineStageEntity firstStage = stageRepository
                .findByTenantIdAndPipelineIdOrderByPositionAsc(tenantId, pipeline.getId()).stream()
                .findFirst()
                .orElseThrow(() -> AppException.unprocessable("NO_STAGE", "The default pipeline has no stage."));

        Map<String, MembershipLookup.MemberInfo> membersByEmail = new HashMap<>();
        List<MembershipLookup.MemberInfo> members = membershipLookup.activeMembers(tenantId);
        if (members != null) {
            for (MembershipLookup.MemberInfo member : members) {
                membersByEmail.put(member.email().toLowerCase(Locale.ROOT), member);
            }
        }

        int imported = 0;
        int updated = 0;
        int skipped = 0;
        int failed = 0;
        int poolIndex = 0;
        Instant now = clock.instant();
        for (Map<String, Object> row : readStaged(batch)) {
            int rowNumber = ((Number) row.get("rowNumber")).intValue();
            List<?> errors = row.get("errors") instanceof List<?> list ? list : List.of();
            if (!errors.isEmpty()) {
                failed++;
                continue;
            }
            String duplicateKind = str(row.get("duplicateKind"));
            String duplicateLeadId = str(row.get("duplicateLeadId"));
            String decision = decisions.getOrDefault(rowNumber, "SKIP");
            if (duplicateKind != null && !"IMPORT_ANYWAY".equals(decision)) {
                if ("EXISTING".equals(duplicateKind) && "UPDATE".equals(decision) && duplicateLeadId != null) {
                    try {
                        if (updateExistingLead(tenantId, actorId, UUID.fromString(duplicateLeadId), row, now)) {
                            updated++;
                        } else {
                            failed++;
                        }
                    } catch (RuntimeException ex) {
                        failed++;
                    }
                } else {
                    skipped++;
                }
                continue;
            }
            try {
                UUID ownerId = null;
                switch (mode) {
                    case "SINGLE" -> ownerId = employeeIds.get(0);
                    case "ROUND_ROBIN" -> ownerId = employeeIds.get(poolIndex++ % employeeIds.size());
                    case "FILE_COLUMN" -> {
                        String assigned = str(row.get("assignedToEmail"));
                        if (assigned != null) {
                            MembershipLookup.MemberInfo member = membersByEmail.get(assigned.toLowerCase(Locale.ROOT));
                            ownerId = member == null ? null : member.userId();
                        }
                    }
                    default -> ownerId = null;
                }
                UUID sourceId = row.get("sourceId") == null ? null : UUID.fromString(String.valueOf(row.get("sourceId")));
                UUID campaignId = null;
                String campaignName = str(row.get("campaign"));
                if (sourceId != null && campaignName != null) {
                    CampaignEntity campaign = sourceCampaignService.getOrCreateCampaign(
                            tenantId, sourceId, campaignName, null);
                    campaignId = campaign == null ? null : campaign.getId();
                }
                LeadEntity lead = new LeadEntity(
                        UUID.randomUUID(), tenantId, pipeline.getId(), firstStage.getId(), ownerId,
                        str(row.get("name")), str(row.get("phone")), str(row.get("email")),
                        null, null, "INR", null, "ACTIVE", actorId, now, now, null);
                lead.updateBranding(str(row.get("company")), sourceId, campaignId, "MEDIUM", null, null, now);
                lead.setImportContext(batch.getId(), null, Map.of("importRow", String.valueOf(rowNumber)));
                if (ownerId != null) {
                    lead.changeOwner(ownerId, now);
                }
                leadRepository.save(lead);
                if (ownerId == null && "FILE_COLUMN".equals(mode)) {
                    assignmentService.tryAssign(tenantId, lead, actorId);
                }
                Map<String, Object> after = new HashMap<>(lead.snapshot());
                after.put("importBatchId", batch.getId().toString());
                after.put("message", "Created by Bulk Import");
                activityRepository.save(new LeadActivityEntity(
                        UUID.randomUUID(), tenantId, lead.getId(), actorId, "LEAD_CREATED",
                        Map.of(), after, "Created by Bulk Import", correlationOrNull(), now));
                imported++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        batch.complete(mode, imported, updated, skipped, failed, now);
        importBatchRepository.save(batch);
        auditService.record(tenantId, actorId, "LEADS_IMPORTED", "IMPORT_BATCH", batch.getId(), null,
                Map.of("imported", imported, "updated", updated, "skipped", skipped, "failed", failed), null);
        return new ImportCommitResponse(batch.getId(), imported, updated, skipped, failed);
    }

    private boolean updateExistingLead(UUID tenantId, UUID actorId, UUID leadId,
                                       Map<String, Object> row, Instant now) {
        LeadEntity lead = leadRepository.findByIdAndTenantIdAndStatus(leadId, tenantId, "ACTIVE").orElse(null);
        if (lead == null) {
            return false;
        }
        lead.updateDetails(
                firstNonBlank(str(row.get("name")), lead.getName()),
                firstNonBlank(str(row.get("phone")), lead.getPhone()),
                firstNonBlank(str(row.get("email")), lead.getEmail()),
                lead.getBudgetMin(), lead.getBudgetMax(), lead.getCurrency(), lead.getPreferredLocation(), now);
        UUID sourceId = row.get("sourceId") == null ? lead.getSourceId()
                : UUID.fromString(String.valueOf(row.get("sourceId")));
        UUID campaignId = lead.getCampaignId();
        String campaignName = str(row.get("campaign"));
        if (sourceId != null && campaignName != null) {
            CampaignEntity campaign = sourceCampaignService.getOrCreateCampaign(tenantId, sourceId, campaignName, null);
            campaignId = campaign == null ? campaignId : campaign.getId();
        }
        lead.updateBranding(firstNonBlank(str(row.get("company")), lead.getCompany()),
                sourceId, campaignId, lead.getPriority(), lead.getSite(), lead.getNextFollowupAt(), now);
        leadRepository.save(lead);
        Map<String, Object> after = new HashMap<>(lead.snapshot());
        after.put("message", "Updated by Bulk Import");
        activityRepository.save(new LeadActivityEntity(
                UUID.randomUUID(), tenantId, lead.getId(), actorId, "LEAD_UPDATED_BY_IMPORT",
                Map.of(), after, "Updated by Bulk Import", correlationOrNull(), now));
        return true;
    }

    private void validateAssignMode(UUID tenantId, ImportAssignRequest request) {
        List<UUID> ids = request.employeeIds() == null ? List.of() : request.employeeIds();
        switch (request.mode()) {
            case "ROUND_ROBIN" -> {
                if (ids.isEmpty()) {
                    throw AppException.badRequest("IMPORT_POOL_REQUIRED", "Select at least one employee for round robin assignment.");
                }
                for (UUID id : ids) {
                    if (!membershipLookup.isActiveMember(id, tenantId)) {
                        throw AppException.unprocessable("POOL_MEMBER_NOT_A_MEMBER", "A selected employee is not an active workspace member.");
                    }
                }
            }
            case "SINGLE" -> {
                if (ids.isEmpty()) {
                    throw AppException.badRequest("IMPORT_ASSIGNEE_REQUIRED", "Select an employee for single-owner assignment.");
                }
                if (!membershipLookup.isActiveMember(ids.get(0), tenantId)) {
                    throw AppException.unprocessable("ASSIGNEE_NOT_A_MEMBER", "The selected employee is not an active workspace member.");
                }
            }
            default -> {
                // FILE_COLUMN and UNASSIGNED need no employee selection.
            }
        }
    }

    // ---------- Excel export (FR-04..FR-09) ----------

    public ExportOutcome exportOrJob(ExportLeadsRequest requestInput) {
        final ExportLeadsRequest request = requestInput == null
                ? new ExportLeadsRequest(null, null, null, null, null, null, null, null, null, null, null)
                : requestInput;
        UUID tenantId = requirePermission(Permission.EXPORT_LEADS);
        UUID actorId = currentContext.requireUserId();
        long total = countForExport(tenantId, request);
        if (total > MAX_SYNC_EXPORT_ROWS) {
            ExportJobEntity job = createJob(tenantId, actorId, request);
            CompletableFuture.runAsync(() -> generateJobFile(job.getId(), tenantId, actorId, request));
            return new ExportOutcome(null, null, toJobResponse(job));
        }
        List<LeadEntity> leads = fetchForExport(tenantId, request);
        byte[] bytes = buildWorkbook(tenantId, leads);
        Map<String, Object> after = new HashMap<>();
        after.put("rowCount", leads.size());
        after.put("selectedOnly", request.leadIds() != null && !request.leadIds().isEmpty());
        auditService.record(tenantId, actorId, "LEADS_EXPORTED", "LEAD", null, null, after, correlationOrNull());
        return new ExportOutcome(bytes, exportFileName(clock.instant()), null);
    }

    @Transactional(readOnly = true)
    public ExportJobResponse exportJob(UUID jobId) {
        UUID tenantId = requirePermission(Permission.EXPORT_LEADS);
        UUID actorId = currentContext.requireUserId();
        ExportJobEntity job = exportJobRepository.findByIdAndTenantId(jobId, tenantId)
                .orElseThrow(() -> AppException.notFound("EXPORT_JOB_NOT_FOUND", "Export job is not available in this workspace."));
        requireJobOwner(job, actorId);
        return toJobResponse(job);
    }

    @Transactional(readOnly = true)
    public Path exportJobFile(UUID jobId) {
        UUID tenantId = requirePermission(Permission.EXPORT_LEADS);
        UUID actorId = currentContext.requireUserId();
        ExportJobEntity job = exportJobRepository.findByIdAndTenantId(jobId, tenantId)
                .orElseThrow(() -> AppException.notFound("EXPORT_JOB_NOT_FOUND", "Export job is not available in this workspace."));
        requireJobOwner(job, actorId);
        if (!"COMPLETED".equals(job.getStatus()) || job.getFilePath() == null) {
            throw AppException.unprocessable("EXPORT_NOT_READY", "The export file is not ready yet.");
        }
        Path path = Path.of(job.getFilePath());
        if (!Files.exists(path)) {
            throw AppException.notFound("EXPORT_FILE_MISSING", "The export file is no longer available.");
        }
        return path;
    }

    public Path readyJobFile(UUID jobId) {
        return exportJobFile(jobId);
    }

    private void generateJobFile(UUID jobId, UUID tenantId, UUID actorId, ExportLeadsRequest request) {
        ExportJobEntity job = exportJobRepository.findById(jobId).orElse(null);
        if (job == null) {
            return;
        }
        try {
            job.markRunning(clock.instant());
            exportJobRepository.save(job);
            List<LeadEntity> leads = fetchForExport(tenantId, request);
            byte[] bytes = buildWorkbook(tenantId, leads);
            Path dir = Path.of(System.getProperty("java.io.tmpdir"), "ulp-exports");
            Files.createDirectories(dir);
            Path file = dir.resolve(jobId + ".xlsx");
            Files.write(file, bytes);
            job.markCompleted(file.toString(), leads.size(), clock.instant());
            exportJobRepository.save(job);
            auditService.record(tenantId, actorId, "LEADS_EXPORTED", "LEAD", null, null,
                    Map.of("rowCount", leads.size(), "jobId", jobId.toString()), correlationOrNull());
        } catch (RuntimeException | IOException ex) {
            log.error("Export job {} failed: {}", jobId, ex.getMessage());
            job.markFailed(ex.getMessage(), clock.instant());
            exportJobRepository.save(job);
        }
    }

    private ExportJobEntity createJob(UUID tenantId, UUID actorId, ExportLeadsRequest request) {
        String filters;
        try {
            filters = objectMapper.writeValueAsString(request);
        } catch (IOException ex) {
            filters = "{}";
        }
        Instant now = clock.instant();
        ExportJobEntity job = new ExportJobEntity(UUID.randomUUID(), tenantId, actorId, "PENDING", filters, now, now);
        return exportJobRepository.save(job);
    }

    private long countForExport(UUID tenantId, ExportLeadsRequest request) {
        if (request.leadIds() != null && !request.leadIds().isEmpty()) {
            return request.leadIds().size();
        }
        var page = leadRepository.searchV2(tenantId, searchOf(request), phoneSuffixOf(request),
                stageIdsForExport(tenantId, request),
                sourceActive(request), idsOrNil(request.sourceIds()),
                campaignActive(request), idsOrNil(request.campaignIds()),
                ownerActive(request), idsOrNil(request.assigneeIds()),
                Boolean.TRUE.equals(request.includeUnassigned()),
                "unassigned".equalsIgnoreCase(request.tab()),
                "untouched".equalsIgnoreCase(request.tab()),
                request.dateFrom() == null ? Instant.EPOCH : request.dateFrom(), request.dateTo() == null ? Instant.parse("9999-12-31T23:59:59Z") : request.dateTo(), request.importBatchId() != null, request.importBatchId() == null ? NIL_UUID : request.importBatchId(), "createdDesc",
                PageRequest.of(0, 1));
        return page.getTotalElements();
    }

    private List<LeadEntity> fetchForExport(UUID tenantId, ExportLeadsRequest request) {
        if (request.leadIds() != null && !request.leadIds().isEmpty()) {
            return leadRepository.findByTenantIdAndStatusAndIdInOrderByCreatedAtDesc(
                    tenantId, "ACTIVE", request.leadIds());
        }
        List<LeadEntity> all = new ArrayList<>();
        int pageNumber = 0;
        int pageSize = 500;
        while (true) {
            var page = leadRepository.searchV2(tenantId, searchOf(request), phoneSuffixOf(request),
                    stageIdsForExport(tenantId, request),
                    sourceActive(request), idsOrNil(request.sourceIds()),
                    campaignActive(request), idsOrNil(request.campaignIds()),
                    ownerActive(request), idsOrNil(request.assigneeIds()),
                    Boolean.TRUE.equals(request.includeUnassigned()),
                    "unassigned".equalsIgnoreCase(request.tab()),
                    "untouched".equalsIgnoreCase(request.tab()),
                    request.dateFrom() == null ? Instant.EPOCH : request.dateFrom(), request.dateTo() == null ? Instant.parse("9999-12-31T23:59:59Z") : request.dateTo(), request.importBatchId() != null, request.importBatchId() == null ? NIL_UUID : request.importBatchId(), "createdDesc",
                    PageRequest.of(pageNumber, pageSize));
            all.addAll(page.getContent());
            if (!page.hasNext()) {
                break;
            }
            pageNumber++;
        }
        return all;
    }

    private List<UUID> stageIdsForExport(UUID tenantId, ExportLeadsRequest request) {
        List<PipelineStageEntity> all = stageRepository.findByTenantId(tenantId);
        Set<UUID> allowed = all.stream().map(PipelineStageEntity::getId)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        if (request.stageIds() != null && !request.stageIds().isEmpty()) {
            allowed.retainAll(new LinkedHashSet<>(request.stageIds()));
        }
        String tab = request.tab() == null ? "all" : request.tab().toLowerCase(Locale.ROOT);
        if ("converted".equals(tab) || "lost".equals(tab)) {
            String type = "converted".equals(tab) ? "CONVERTED" : "LOST";
            allowed.retainAll(all.stream().filter(s -> type.equals(s.getStageType()))
                    .map(PipelineStageEntity::getId).collect(java.util.stream.Collectors.toSet()));
        }
        return allowed.isEmpty() ? List.of(NIL_UUID) : List.copyOf(allowed);
    }

    private byte[] buildWorkbook(UUID tenantId, List<LeadEntity> leads) {
        Map<UUID, String> stageNames = stageRepository.findByTenantId(tenantId).stream()
                .collect(java.util.stream.Collectors.toMap(PipelineStageEntity::getId,
                        PipelineStageEntity::getName, (a, b) -> a));
        Map<UUID, String> sourceNames = sourceRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .collect(java.util.stream.Collectors.toMap(LeadSourceEntity::getId,
                        LeadSourceEntity::getName, (a, b) -> a));
        Map<UUID, String> campaignNames = campaignRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .collect(java.util.stream.Collectors.toMap(CampaignEntity::getId,
                        CampaignEntity::getName, (a, b) -> a));
        List<MembershipLookup.MemberInfo> members = membershipLookup.activeMembers(tenantId);
        Map<UUID, String> memberNames = members == null ? Map.of() : members.stream()
                .collect(java.util.stream.Collectors.toMap(MembershipLookup.MemberInfo::userId,
                        MembershipLookup.MemberInfo::fullName, (a, b) -> a));
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Leads");
            Row header = sheet.createRow(0);
            for (int i = 0; i < EXPORT_HEADERS.size(); i++) {
                header.createCell(i).setCellValue(EXPORT_HEADERS.get(i));
                sheet.setColumnWidth(i, 22 * 256);
            }
            int rowIndex = 1;
            for (LeadEntity lead : leads) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(lead.getName());
                row.createCell(1).setCellValue(lead.getPhone() == null ? "" : lead.getPhone());
                row.createCell(2).setCellValue(lead.getEmail() == null ? "" : lead.getEmail());
                row.createCell(3).setCellValue(lead.getCompany() == null ? "" : lead.getCompany());
                row.createCell(4).setCellValue(lead.getSourceId() == null ? "" : sourceNames.getOrDefault(lead.getSourceId(), ""));
                row.createCell(5).setCellValue(lead.getCampaignId() == null ? "" : campaignNames.getOrDefault(lead.getCampaignId(), ""));
                row.createCell(6).setCellValue(stageNames.getOrDefault(lead.getStageId(), ""));
                row.createCell(7).setCellValue(lead.getPriority());
                row.createCell(8).setCellValue(lead.getOwnerId() == null ? "Unassigned"
                        : memberNames.getOrDefault(lead.getOwnerId(), ""));
                row.createCell(9).setCellValue(formatIst(lead.getNextFollowupAt()));
                row.createCell(10).setCellValue(formatIst(lead.getCreatedAt()));
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to build export file.", ex);
        }
    }

    private ImportBatchEntity batch(UUID tenantId, UUID batchId) {
        return importBatchRepository.findByIdAndTenantId(batchId, tenantId)
                .orElseThrow(() -> AppException.notFound("IMPORT_BATCH_NOT_FOUND", "Import batch is not available in this workspace."));
    }

    private void saveBatch(ImportBatchEntity batch) {
        importBatchRepository.save(batch);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readStaged(ImportBatchEntity batch) {
        try {
            return objectMapper.readValue(batch.getPayloadJson(), new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read staged import rows.", ex);
        }
    }

    private ImportReviewResponse reviewResponse(ImportBatchEntity batch, List<Map<String, Object>> staged) {
        List<ImportReviewResponse.Row> rows = staged.stream().map(row -> new ImportReviewResponse.Row(
                ((Number) row.get("rowNumber")).intValue(),
                str(row.get("name")), str(row.get("phone")), str(row.get("email")),
                str(row.get("sourceName")), str(row.get("campaign")),
                row.get("errors") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of(),
                row.get("duplicateLeadId") == null ? null : UUID.fromString(String.valueOf(row.get("duplicateLeadId"))),
                str(row.get("duplicateLeadName")),
                str(row.get("duplicateKind")))).toList();
        return new ImportReviewResponse(batch.getId(), batch.getFileName(), batch.getTotalRows(),
                batch.getValidRows(), batch.getErrorRows(), batch.getDuplicateRows(), rows);
    }

    private List<Map<String, String>> parseExcel(MultipartFile file) throws IOException {
        List<Map<String, String>> result = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheet("Leads");
            if (sheet == null && workbook.getNumberOfSheets() > 0) {
                sheet = workbook.getSheetAt(0);
            }
            if (sheet == null) {
                return result;
            }
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                return result;
            }
            Map<Integer, String> columns = new LinkedHashMap<>();
            for (int i = headerRow.getFirstCellNum(); i < headerRow.getLastCellNum(); i++) {
                Cell cell = headerRow.getCell(i);
                if (cell == null) {
                    continue;
                }
                String header = formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT);
                if (!header.isEmpty()) {
                    columns.put(i, header);
                }
            }
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                Map<String, String> values = new LinkedHashMap<>();
                boolean any = false;
                for (Map.Entry<Integer, String> column : columns.entrySet()) {
                    Cell cell = row.getCell(column.getKey());
                    String value = cell == null ? "" : formatter.formatCellValue(cell).trim();
                    if (!value.isEmpty()) {
                        any = true;
                    }
                    values.put(column.getValue(), value);
                }
                if (!any) {
                    continue;
                }
                values.put("_rowNumber", String.valueOf(r + 1));
                result.add(values);
            }
        }
        return result;
    }

    private List<Map<String, String>> parseCsv(String text) {
        List<List<String>> records = parseCsvRecords(text);
        if (records.isEmpty()) {
            return List.of();
        }
        List<String> headers = records.get(0).stream().map(v -> v.trim().toLowerCase(Locale.ROOT)).toList();
        List<Map<String, String>> result = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            List<String> record = records.get(i);
            Map<String, String> values = new LinkedHashMap<>();
            boolean any = false;
            for (int c = 0; c < headers.size(); c++) {
                String value = c < record.size() ? trim(record.get(c)) : null;
                if (value != null) {
                    any = true;
                }
                values.put(headers.get(c), value == null ? "" : value);
            }
            if (!any) {
                continue;
            }
            values.put("_rowNumber", String.valueOf(i + 1));
            result.add(values);
        }
        return result;
    }

    private List<List<String>> parseCsvRecords(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                current.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                current.add(field.toString());
                field.setLength(0);
                records.add(new ArrayList<>(current));
                current.clear();
            } else {
                field.append(c);
            }
        }
        if (field.length() > 0 || !current.isEmpty()) {
            current.add(field.toString());
            records.add(current);
        }
        return records;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private void requireJobOwner(ExportJobEntity job, UUID actorId) {
        if (!job.getRequestedBy().equals(actorId)) {
            authorizationService.requirePermission(actorId, job.getTenantId(), Permission.EXPORT_LEADS);
            // Export permission alone is not enough to download another user's job file.
            throw AppException.forbidden("EXPORT_JOB_ACCESS_DENIED", "Only the user who requested this export can download it.");
        }
    }

    private ExportJobResponse toJobResponse(ExportJobEntity job) {
        return new ExportJobResponse(job.getId(), job.getStatus(), job.getRowCount(), job.getCreatedAt(), job.getError());
    }

    private String exportFileName(Instant instant) {
        String stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm", Locale.ROOT)
                .withZone(IST).format(instant);
        return "leads_export_" + stamp + ".xlsx";
    }

    private static String formatIst(Instant instant) {
        if (instant == null) {
            return "";
        }
        return EXPORT_DATE_FORMAT.format(instant)
                .replace("AM", "am").replace("PM", "pm");
    }

    private static String searchOf(ExportLeadsRequest request) {
        return request.search() == null || request.search().isBlank() ? "" : request.search().trim();
    }

    private static String phoneSuffixOf(ExportLeadsRequest request) {
        String search = searchOf(request);
        String suffix = PhoneNormalizer.searchSuffix(search); return suffix == null ? "" : suffix;
    }

    private static boolean sourceActive(ExportLeadsRequest request) {
        return request.sourceIds() != null && !request.sourceIds().isEmpty();
    }

    private static boolean campaignActive(ExportLeadsRequest request) {
        return request.campaignIds() != null && !request.campaignIds().isEmpty();
    }

    private static boolean ownerActive(ExportLeadsRequest request) {
        return (request.assigneeIds() != null && !request.assigneeIds().isEmpty())
                || Boolean.TRUE.equals(request.includeUnassigned());
    }

    private static List<UUID> idsOrNil(List<UUID> ids) {
        return ids == null || ids.isEmpty() ? List.of(NIL_UUID) : ids;
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String firstNonBlank(String candidate, String fallback) {
        return candidate == null || candidate.isBlank() ? fallback : candidate;
    }

    private UUID correlationOrNull() {
        try {
            return UUID.fromString(com.universalleads.common.security.CorrelationContext.get());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
