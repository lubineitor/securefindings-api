package com.securefindings.audit.domain;

public enum AuditAction {
    CREATED,
    UPDATED,
    STATUS_CHANGED,
    SEVERITY_CHANGED,
    DUE_DATE_CHANGED,
    ASSET_LINK_CHANGED,
    DELETED,
    COMMENTED,
    COMMENT_EDITED
}
