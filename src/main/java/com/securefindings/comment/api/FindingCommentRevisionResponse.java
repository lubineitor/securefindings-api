package com.securefindings.comment.api;

import java.time.Instant;
import java.util.UUID;

import com.securefindings.comment.domain.FindingCommentRevision;

public record FindingCommentRevisionResponse(
        UUID id,
        UUID commentId,
        UUID findingId,
        String previousContent,
        String newContent,
        String editor,
        Instant editedAt,
        String requestId) {

    public static FindingCommentRevisionResponse from(
            FindingCommentRevision revision) {
        return new FindingCommentRevisionResponse(
                revision.id(),
                revision.commentId(),
                revision.findingId(),
                revision.previousContent(),
                revision.newContent(),
                revision.editor(),
                revision.editedAt(),
                revision.requestId());
    }
}