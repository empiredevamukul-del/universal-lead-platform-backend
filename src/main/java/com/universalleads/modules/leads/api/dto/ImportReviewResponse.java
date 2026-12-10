package com.universalleads.modules.leads.api.dto;

import java.util.List;
import java.util.UUID;

public record ImportReviewResponse(
        UUID batchId,
        String fileName,
        int totalRows,
        int validRows,
        int errorRows,
        int duplicateRows,
        List<Row> rows
) {
    public record Row(
            int rowNumber,
            String name,
            String phone,
            String email,
            String source,
            String campaign,
            List<String> errors,
            UUID duplicateLeadId,
            String duplicateLeadName,
            String duplicateKind
    ) {
    }
}
