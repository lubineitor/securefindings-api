package com.securefindings.comment.persistence;

import java.time.Instant;
import java.util.UUID;

import com.securefindings.comment.domain.FindingCommentRevision;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "finding_comment_revisions")
public class FindingCommentRevisionEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "comment_id", nullable = false, updatable = false)
    private UUID commentId;

    @Column(name = "finding_id", nullable = false, updatable = false)
    private UUID findingId;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "previous_content", nullable = false, length = 5000, updatable = false)
    private String previousContent;

    @Column(name = "new_content", nullable = false, length = 5000, updatable = false)
    private String newContent;

    @Column(name = "editor", nullable = false, length = 255, updatable = false)
    private String editor;

    @Column(name = "edited_at", nullable = false, updatable = false)
    private Instant editedAt;

    @Column(name = "request_id", length = 64, updatable = false)
    private String requestId;

    protected FindingCommentRevisionEntity() {
    }

    public FindingCommentRevisionEntity(FindingCommentRevision revision) {
        this.id = revision.id();
        this.commentId = revision.commentId();
        this.findingId = revision.findingId();
        this.organizationId = revision.organizationId();
        this.previousContent = revision.previousContent();
        this.newContent = revision.newContent();
        this.editor = revision.editor();
        this.editedAt = revision.editedAt();
        this.requestId = revision.requestId();
    }

    public FindingCommentRevision toDomain() {
        return new FindingCommentRevision(
                id,
                commentId,
                findingId,
                organizationId,
                previousContent,
                newContent,
                editor,
                editedAt,
                requestId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getCommentId() {
        return commentId;
    }

    public UUID getFindingId() {
        return findingId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getPreviousContent() {
        return previousContent;
    }

    public String getNewContent() {
        return newContent;
    }

    public String getEditor() {
        return editor;
    }

    public Instant getEditedAt() {
        return editedAt;
    }

    public String getRequestId() {
        return requestId;
    }
}