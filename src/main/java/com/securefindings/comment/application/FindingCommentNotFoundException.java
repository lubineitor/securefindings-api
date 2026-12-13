package com.securefindings.comment.application;

import java.util.UUID;

public class FindingCommentNotFoundException extends RuntimeException {

    private final UUID commentId;

    public FindingCommentNotFoundException(UUID commentId) {
        super("No se encontró el comentario: " + commentId);
        this.commentId = commentId;
    }

    public UUID commentId() {
        return commentId;
    }
}