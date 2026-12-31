CREATE INDEX idx_finding_audit_organization_occurred_at_id
    ON finding_audit (organization_id, occurred_at, id);

CREATE INDEX idx_asset_audit_organization_occurred_at_id
    ON asset_audit (organization_id, occurred_at, id);
