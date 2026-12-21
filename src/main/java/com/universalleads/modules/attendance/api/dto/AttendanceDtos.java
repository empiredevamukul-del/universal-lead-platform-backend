package com.universalleads.modules.attendance.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public final class AttendanceDtos {

    private AttendanceDtos() {
    }

    public record AttendanceResponse(
            UUID id, UUID userId, String employeeName, String month,
            int workingDays, int availableDays, int leaves, int permissionDays, int lateMark, int halfday,
            BigDecimal deductDays, BigDecimal netPay, BigDecimal leaveCarryForward
    ) {
    }

    public record UpsertAttendanceRequest(
            @NotNull @Min(0) Integer workingDays,
            @NotNull @Min(0) Integer leaves,
            @NotNull @Min(0) Integer permissionDays,
            @NotNull @Min(0) Integer lateMark,
            @NotNull @Min(0) Integer halfday,
            @DecimalMin("0") BigDecimal deductDays,
            @DecimalMin("0") BigDecimal netPay,
            @DecimalMin("0") BigDecimal leaveCarryForward
    ) {
    }
}
