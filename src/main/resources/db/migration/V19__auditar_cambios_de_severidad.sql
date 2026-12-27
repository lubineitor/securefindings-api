ALTER TABLE finding_audit
    ADD COLUMN previous_severity VARCHAR(20),
    ADD COLUMN new_severity VARCHAR(20);

ALTER TABLE finding_audit
    DROP CONSTRAINT ck_finding_audit_action;

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_action
        CHECK (action IN (
            'CREATED',
            'UPDATED',
            'STATUS_CHANGED',
            'SEVERITY_CHANGED',
            'DELETED',
            'COMMENTED',
            'COMMENT_EDITED'
        ));

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_severity_change
        CHECK (
            (
                action = 'SEVERITY_CHANGED'
                AND previous_severity IS NOT NULL
                AND new_severity IS NOT NULL
                AND previous_severity <> new_severity
            )
            OR (
                action <> 'SEVERITY_CHANGED'
                AND previous_severity IS NULL
                AND new_severity IS NULL
            )
        );

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_severity_values
        CHECK (
            (previous_severity IS NULL OR previous_severity IN (
                'CRITICAL',
                'HIGH',
                'MEDIUM',
                'LOW'
            ))
            AND
            (new_severity IS NULL OR new_severity IN (
                'CRITICAL',
                'HIGH',
                'MEDIUM',
                'LOW'
            ))
        );
