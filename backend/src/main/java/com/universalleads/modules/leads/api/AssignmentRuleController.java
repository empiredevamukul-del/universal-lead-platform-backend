package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.AssignmentRuleRequest;
import com.universalleads.modules.leads.api.dto.AssignmentRuleResponse;
import com.universalleads.modules.leads.api.dto.ReorderAssignmentRulesRequest;
import com.universalleads.modules.leads.api.dto.TestAssignmentRequest;
import com.universalleads.modules.leads.api.dto.TestAssignmentResponse;
import com.universalleads.modules.leads.application.AssignmentRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Assignment Rules", description = "Round-robin assignment rules (Admin only).")
@RestController
@RequestMapping("/api/v1/assignment-rules")
@SecurityRequirement(name = "sessionCookie")
public class AssignmentRuleController {

    private final AssignmentRuleService service;

    public AssignmentRuleController(AssignmentRuleService service) {
        this.service = service;
    }

    @Operation(summary = "List round-robin rules in priority order.")
    @GetMapping
    public List<AssignmentRuleResponse> list() {
        return service.listRules();
    }

    @Operation(summary = "Create a round-robin rule.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentRuleResponse create(@Valid @RequestBody AssignmentRuleRequest request) {
        return service.createRule(request);
    }

    @Operation(summary = "Update a rule, its pool, options and fallback.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{ruleId}")
    public AssignmentRuleResponse update(@PathVariable UUID ruleId,
                                         @Valid @RequestBody AssignmentRuleRequest request) {
        return service.updateRule(ruleId, request);
    }

    @Operation(summary = "Reorder rules by priority (drag-handle order).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/reorder")
    public List<AssignmentRuleResponse> reorder(@Valid @RequestBody ReorderAssignmentRulesRequest request) {
        return service.reorderRules(request);
    }

    @Operation(summary = "Dry-run: which rule and person would receive a lead with this source/campaign.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/test")
    public TestAssignmentResponse test(@Valid @RequestBody TestAssignmentRequest request) {
        return service.testRule(request);
    }
}
