ALTER TABLE finding_audit
    ADD COLUMN previous_due_at TIMESTAMPTZ,
    ADD COLUMN new_due_at TIMESTAMPTZ;

ALTER TABLE finding_audit
    DROP CONSTRAINT ck_finding_audit_action;

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_action
        CHECK (action IN (
            'CREATED',
            'UPDATED',
            'STATUS_CHANGED',
            'SEVERITY_CHANGED',
            'DUE_DATE_CHANGED',
            'DELETED',
            'COMMENTED',
            'COMMENT_EDITED'
        ));

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_due_date_change
        CHECK (
            (
                action = 'DUE_DATE_CHANGED'
                AND previous_due_at IS DISTINCT FROM new_due_at
            )
            OR (
                action <> 'DUE_DATE_CHANGED'
                AND previous_due_at IS NULL
                AND new_due_at IS NULL
            )
        );
