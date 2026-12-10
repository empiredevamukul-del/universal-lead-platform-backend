package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.ExportLeadsRequest;
import com.universalleads.modules.leads.application.ImportExportService;
import com.universalleads.modules.leads.api.dto.ImportAssignRequest;
import com.universalleads.modules.leads.api.dto.ImportCommitRequest;
import com.universalleads.modules.leads.api.dto.ImportCommitResponse;
import com.universalleads.modules.leads.api.dto.ImportReviewResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;

@Tag(name = "Lead Import/Export", description = "Template download, bulk import wizard backend and Excel export (BRD 3.2/3.3).")
@RestController
@RequestMapping("/api/v1/leads")
@SecurityRequirement(name = "sessionCookie")
public class ImportExportController {

    private final ImportExportService service;

    public ImportExportController(ImportExportService service) {
        this.service = service;
    }

    @Operation(summary = "Download the bulk-import Excel template (Leads + Instructions sheets).")
    @GetMapping("/import/template")
    public ResponseEntity<byte[]> template() {
        byte[] bytes = service.template();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Lead_Import_Template.xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @Operation(summary = "Upload a file to validate and de-dupe (wizard Step 2 Review).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping(value = "/import/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportReviewResponse upload(@RequestParam("file") MultipartFile file) {
        return service.upload(file);
    }

    @Operation(summary = "Choose owner assignment for a staged import (wizard Step 3 Assign).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/import/{batchId}/assign")
    public ImportReviewResponse assign(@PathVariable UUID batchId,
                                       @Valid @RequestBody ImportAssignRequest request) {
        return service.assign(batchId, request);
    }

    @Operation(summary = "Commit a staged import (wizard Step 4 Import) with per-duplicate decisions.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/import/{batchId}/commit")
    public ImportCommitResponse commit(@PathVariable UUID batchId,
                                       @RequestBody(required = false) ImportCommitRequest request) {
        return service.commit(batchId, request == null ? new ImportCommitRequest(java.util.Map.of()) : request);
    }

    @Operation(summary = "Export leads matching current filters to Excel. Over 10,000 rows returns 202 with a background job.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/export")
    public ResponseEntity<?> export(@RequestBody(required = false) ExportLeadsRequest request) {
        ImportExportService.ExportOutcome outcome = service.exportOrJob(request);
        if (outcome.job() != null) {
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(outcome.job());
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + outcome.fileName())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(outcome.bytes());
    }

    @Operation(summary = "Check status of a background export job.")
    @GetMapping("/export/jobs/{jobId}")
    public Object exportJob(@PathVariable UUID jobId) {
        return service.exportJob(jobId);
    }

    @Operation(summary = "Download a completed background export file.")
    @GetMapping("/export/jobs/{jobId}/download")
    public ResponseEntity<byte[]> exportJobDownload(@PathVariable UUID jobId) throws IOException {
        byte[] bytes = Files.readAllBytes(service.exportJobFile(jobId));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=leads_export_" + jobId + ".xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}
