package com.universalleads.modules.authorization.application;

import com.universalleads.modules.authorization.api.Permission;

import java.util.EnumSet;
import java.util.Set;

final class RolePermissions {

    private static final Set<Permission> OWNER = EnumSet.allOf(Permission.class);

    private static final Set<Permission> ADMIN = EnumSet.allOf(Permission.class);

    private static final Set<Permission> MANAGER = EnumSet.of(
            Permission.WORKSPACE_READ,
            Permission.MEMBER_READ,
            Permission.LEAD_CREATE,
            Permission.LEAD_READ,
            Permission.LEAD_UPDATE,
            Permission.LEAD_ASSIGN,
            Permission.TASK_MANAGE,
            Permission.REPORT_READ,
            Permission.EXPORT_LEADS,
            Permission.IMPORT_LEADS,
            Permission.MARKETING_MANAGE,
            Permission.ATTENDANCE_MANAGE
    );

    private static final Set<Permission> EMPLOYEE = EnumSet.of(
            Permission.WORKSPACE_READ,
            Permission.MEMBER_READ,
            Permission.LEAD_CREATE,
            Permission.LEAD_READ,
            Permission.LEAD_UPDATE,
            Permission.TASK_MANAGE
    );

    private RolePermissions() {
    }

    static Set<Permission> forRole(String role) {
        return switch (role) {
            case "OWNER" -> OWNER;
            case "ADMIN" -> ADMIN;
            case "MANAGER" -> MANAGER;
            case "EMPLOYEE" -> EMPLOYEE;
            default -> Set.of();
        };
    }
}
