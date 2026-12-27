ALTER TABLE finding_audit
    ADD COLUMN previous_asset_id UUID,
    ADD COLUMN new_asset_id UUID;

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
            'ASSET_LINK_CHANGED',
            'DELETED',
            'COMMENTED',
            'COMMENT_EDITED'
        ));

ALTER TABLE finding_audit
    ADD CONSTRAINT ck_finding_audit_asset_link_change
        CHECK (
            (
                action = 'ASSET_LINK_CHANGED'
                AND previous_asset_id IS DISTINCT FROM new_asset_id
            )
            OR (
                action <> 'ASSET_LINK_CHANGED'
                AND previous_asset_id IS NULL
                AND new_asset_id IS NULL
            )
        );
