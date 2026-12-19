package com.universalleads.modules.attendance.api;

import com.universalleads.modules.attendance.api.dto.AttendanceDtos.AttendanceResponse;
import com.universalleads.modules.attendance.api.dto.AttendanceDtos.UpsertAttendanceRequest;
import com.universalleads.modules.attendance.application.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Attendance", description = "Monthly per-employee attendance sheet (manual entry).")
@RestController
@RequestMapping("/api/v1/attendance")
@SecurityRequirement(name = "sessionCookie")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Operation(summary = "List attendance rows for a month (YYYY-MM), one per active member.")
    @GetMapping
    public List<AttendanceResponse> list(@RequestParam String month) {
        return attendanceService.listMonth(month);
    }

    @Operation(summary = "Create or update one employee's attendance for a month.")
    @SecurityRequirement(name = "csrfToken")
    @PutMapping("/{userId}")
    public AttendanceResponse upsert(@PathVariable UUID userId,
                                     @RequestParam String month,
                                     @Valid @RequestBody UpsertAttendanceRequest request) {
        return attendanceService.upsert(userId, month, request);
    }
}
