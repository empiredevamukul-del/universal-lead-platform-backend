package com.universalleads.modules.attendance.infrastructure;

import com.universalleads.modules.attendance.domain.AttendanceRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecordEntity, UUID> {

    List<AttendanceRecordEntity> findByTenantIdAndMonthOrderByUserIdAsc(UUID tenantId, String month);

    Optional<AttendanceRecordEntity> findByTenantIdAndUserIdAndMonth(UUID tenantId, UUID userId, String month);
}
