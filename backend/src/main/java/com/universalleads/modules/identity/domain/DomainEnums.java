package com.universalleads.modules.identity.domain;

public final class DomainEnums {

    private DomainEnums() {
    }

    public enum TenantStatus {
        ACTIVE, SUSPENDED
    }

    public enum UserStatus {
        ACTIVE, DISABLED
    }

    public enum MembershipStatus {
        ACTIVE, INACTIVE
    }

    public enum MembershipRole {
        OWNER, ADMIN, MANAGER, EMPLOYEE
    }
}
