package com.universalleads.modules.attendance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_records")
public class AttendanceRecordEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "month", nullable = false)
    private String month;

    @Column(name = "working_days", nullable = false)
    private int workingDays;

    @Column(name = "leaves", nullable = false)
    private int leaves;

    @Column(name = "permission_days", nullable = false)
    private int permissionDays;

    @Column(name = "late_mark", nullable = false)
    private int lateMark;

    @Column(name = "halfday", nullable = false)
    private int halfday;

    @Column(name = "deduct_days", nullable = false)
    private BigDecimal deductDays;

    @Column(name = "net_pay", nullable = false)
    private BigDecimal netPay;

    @Column(name = "leave_carry_forward", nullable = false)
    private BigDecimal leaveCarryForward;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AttendanceRecordEntity() {
    }

    public AttendanceRecordEntity(UUID id, UUID tenantId, UUID userId, String month, int workingDays, int leaves,
                                  int permissionDays, int lateMark, int halfday, BigDecimal deductDays,
                                  BigDecimal netPay, BigDecimal leaveCarryForward, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.userId = userId;
        this.month = month;
        this.workingDays = workingDays;
        this.leaves = leaves;
        this.permissionDays = permissionDays;
        this.lateMark = lateMark;
        this.halfday = halfday;
        this.deductDays = deductDays == null ? BigDecimal.ZERO : deductDays;
        this.netPay = netPay == null ? BigDecimal.ZERO : netPay;
        this.leaveCarryForward = leaveCarryForward == null ? BigDecimal.ZERO : leaveCarryForward;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(int workingDays, int leaves, int permissionDays, int lateMark, int halfday,
                       BigDecimal deductDays, BigDecimal netPay, BigDecimal leaveCarryForward, Instant now) {
        this.workingDays = workingDays;
        this.leaves = leaves;
        this.permissionDays = permissionDays;
        this.lateMark = lateMark;
        this.halfday = halfday;
        this.deductDays = deductDays == null ? BigDecimal.ZERO : deductDays;
        this.netPay = netPay == null ? BigDecimal.ZERO : netPay;
        this.leaveCarryForward = leaveCarryForward == null ? BigDecimal.ZERO : leaveCarryForward;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getUserId() { return userId; }
    public String getMonth() { return month; }
    public int getWorkingDays() { return workingDays; }
    public int getLeaves() { return leaves; }
    public int getPermissionDays() { return permissionDays; }
    public int getLateMark() { return lateMark; }
    public int getHalfday() { return halfday; }
    public BigDecimal getDeductDays() { return deductDays; }
    public BigDecimal getNetPay() { return netPay; }
    public BigDecimal getLeaveCarryForward() { return leaveCarryForward; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
