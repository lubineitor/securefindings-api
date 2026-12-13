ALTER TABLE finding_comments
    ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE finding_audit
    DROP CONSTRAINT ck_finding_audit_action;

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_action
        CHECK (action IN (
            'CREATED',
            'UPDATED',
            'STATUS_CHANGED',
            'DELETED',
            'COMMENTED',
            'COMMENT_EDITED'
        ));