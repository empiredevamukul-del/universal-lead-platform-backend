package com.universalleads.modules.authorization.application;

import com.universalleads.modules.authorization.api.Permission;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RolePermissionsTest {

    @Test
    void managerCanAssignLeadsButCannotConfigureWorkspace() {
        assertThat(RolePermissions.forRole("MANAGER")).contains(Permission.LEAD_ASSIGN);
        assertThat(RolePermissions.forRole("MANAGER")).doesNotContain(Permission.WORKSPACE_UPDATE);
    }

    @Test
    void employeeCannotDeleteLeadsOrExport() {
        assertThat(RolePermissions.forRole("EMPLOYEE")).doesNotContain(Permission.LEAD_DELETE);
        assertThat(RolePermissions.forRole("EMPLOYEE")).doesNotContain(Permission.EXPORT_LEADS);
        assertThat(RolePermissions.forRole("EMPLOYEE")).contains(Permission.MEMBER_READ);
        assertThat(RolePermissions.forRole("EMPLOYEE")).doesNotContain(Permission.MEMBER_INVITE);
    }

    @Test
    void ownerAndAdminHavePlatformPermissions() {
        assertThat(RolePermissions.forRole("OWNER")).contains(Permission.WORKSPACE_UPDATE, Permission.AUDIT_READ);
        assertThat(RolePermissions.forRole("ADMIN")).contains(Permission.MEMBER_MANAGE, Permission.IMPORT_LEADS);
    }

    @Test
    void unknownRoleGetsNoPermissions() {
        assertThat(RolePermissions.forRole("GUEST")).isEmpty();
    }
}
