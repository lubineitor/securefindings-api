CREATE TABLE finding_comment_revisions (
    id UUID PRIMARY KEY,
    comment_id UUID NOT NULL,
    finding_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    previous_content VARCHAR(5000) NOT NULL,
    new_content VARCHAR(5000) NOT NULL,
    editor VARCHAR(255) NOT NULL,
    edited_at TIMESTAMP WITH TIME ZONE NOT NULL,
    request_id VARCHAR(64),

    CONSTRAINT fk_finding_comment_revisions_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_finding_comment_revisions_content
        CHECK (
            length(trim(previous_content)) > 0
            AND length(trim(new_content)) > 0
            AND previous_content <> new_content
        ),

    CONSTRAINT ck_finding_comment_revisions_editor
        CHECK (length(trim(editor)) > 0)
);

CREATE INDEX idx_finding_comment_revisions_history
    ON finding_comment_revisions (
        organization_id,
        finding_id,
        comment_id,
        edited_at,
        id
    );