package com.universalleads.modules.attendance.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.attendance.api.dto.AttendanceDtos.AttendanceResponse;
import com.universalleads.modules.attendance.api.dto.AttendanceDtos.UpsertAttendanceRequest;
import com.universalleads.modules.attendance.domain.AttendanceRecordEntity;
import com.universalleads.modules.attendance.infrastructure.AttendanceRecordRepository;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AttendanceService {

    private final AttendanceRecordRepository attendanceRepository;
    private final MembershipRepository membershipRepository;
    private final UserAccountRepository userRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final Clock clock;

    public AttendanceService(AttendanceRecordRepository attendanceRepository,
                             MembershipRepository membershipRepository,
                             UserAccountRepository userRepository,
                             AuthorizationService authorizationService,
                             CurrentContext currentContext,
                             Clock clock) {
        this.attendanceRepository = attendanceRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.clock = clock;
    }

    /**
     * The only attendance auto-calculation in the system.
     * Available Days = Working Days - Leaves. Change salary/leave rules here (and mirror
     * the same named helper on the frontend) — Net pay and carry-forward stay manual.
     */
    static int calculateAvailableDays(int workingDays, int leaves) {
        return workingDays - leaves;
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> listMonth(String month) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        String normalizedMonth = normalizeMonth(month);
        Map<UUID, AttendanceRecordEntity> records = attendanceRepository
                .findByTenantIdAndMonthOrderByUserIdAsc(tenantId, normalizedMonth)
                .stream()
                .collect(Collectors.toMap(AttendanceRecordEntity::getUserId, Function.identity(), (a, b) -> a));
        return membershipRepository.findByTenantIdAndStatus(tenantId, MembershipStatus.ACTIVE)
                .stream()
                .map(membership -> {
                    UUID userId = membership.getUserId();
                    String name = userRepository.findById(userId).map(u -> u.getFullName()).orElse("Unknown");
                    AttendanceRecordEntity record = records.get(userId);
                    if (record == null) {
                        return new AttendanceResponse(null, userId, name, normalizedMonth,
                                0, 0, 0, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
                    }
                    return toResponse(record, name);
                })
                .toList();
    }

    @Transactional
    public AttendanceResponse upsert(UUID userId, String month, UpsertAttendanceRequest request) {
        UUID tenantId = requirePermission(Permission.ATTENDANCE_MANAGE);
        String normalizedMonth = normalizeMonth(month);
        boolean isMember = membershipRepository.findByTenantIdAndUserIdAndStatus(
                        tenantId, userId, MembershipStatus.ACTIVE).isPresent();
        if (!isMember) {
            throw AppException.notFound("MEMBER_NOT_FOUND", "Employee is not an active workspace member.");
        }
        var now = clock.instant();
        AttendanceRecordEntity record = attendanceRepository
                .findByTenantIdAndUserIdAndMonth(tenantId, userId, normalizedMonth)
                .orElseGet(() -> new AttendanceRecordEntity(UUID.randomUUID(), tenantId, userId, normalizedMonth,
                        0, 0, 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, now, now));
        record.update(request.workingDays(), request.leaves(), request.permissionDays(), request.lateMark(),
                request.halfday(), request.deductDays(), request.netPay(), request.leaveCarryForward(), now);
        attendanceRepository.save(record);
        String name = userRepository.findById(userId).map(u -> u.getFullName()).orElse("Unknown");
        return toResponse(record, name);
    }

    private static AttendanceResponse toResponse(AttendanceRecordEntity r, String name) {
        return new AttendanceResponse(r.getId(), r.getUserId(), name, r.getMonth(), r.getWorkingDays(),
                calculateAvailableDays(r.getWorkingDays(), r.getLeaves()), r.getLeaves(), r.getPermissionDays(),
                r.getLateMark(), r.getHalfday(), r.getDeductDays(), r.getNetPay(), r.getLeaveCarryForward());
    }

    private static String normalizeMonth(String month) {
        if (month == null || !month.matches("\\d{4}-\\d{2}")) {
            throw AppException.badRequest("INVALID_MONTH", "Use month in YYYY-MM format.");
        }
        int monthValue = Integer.parseInt(month.substring(5, 7));
        if (monthValue < 1 || monthValue > 12) {
            throw AppException.badRequest("INVALID_MONTH", "Use month in YYYY-MM format.");
        }
        return month;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }
}
