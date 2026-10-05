package com.research.experimentplatform.model;

// Acciones que quedan en el registro de administracion (admin_audit_log).
public enum AdminAction {
    ADMIN_BOOTSTRAPPED,
    ROLE_CHANGED,
    USER_SUSPENDED,
    USER_REACTIVATED,
    ORGANIZATION_UPDATED,
    ORGANIZATION_MERGED,
    ORGANIZATION_RETIRED,
    VERIFICATION_APPROVED,
    VERIFICATION_REJECTED,
    REPRESENTATIVE_REVOKED
}
