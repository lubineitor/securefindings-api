package com.securefindings.comment.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record FindingCommentRevision(
        UUID id,
        UUID commentId,
        UUID findingId,
        UUID organizationId,
        String previousContent,
        String newContent,
        String editor,
        Instant editedAt,
        String requestId) {

    public FindingCommentRevision {
        Objects.requireNonNull(id, "El identificador de la revisión no puede ser nulo");
        Objects.requireNonNull(commentId, "El identificador del comentario no puede ser nulo");
        Objects.requireNonNull(findingId, "El identificador del hallazgo no puede ser nulo");
        Objects.requireNonNull(
                organizationId,
                "El identificador de la organización no puede ser nulo");
        Objects.requireNonNull(editedAt, "La fecha de edición no puede ser nula");

        validarContenido(previousContent, "El contenido anterior");
        validarContenido(newContent, "El contenido nuevo");

        if (previousContent.equals(newContent)) {
            throw new IllegalArgumentException(
                    "La revisión debe contener un cambio de contenido");
        }

        if (editor == null || editor.isBlank()) {
            throw new IllegalArgumentException("El editor no puede estar vacío");
        }

        if (editor.length() > 255) {
            throw new IllegalArgumentException(
                    "El editor no puede superar los 255 caracteres");
        }

        if (requestId != null && requestId.length() > 64) {
            throw new IllegalArgumentException(
                    "El requestId no puede superar los 64 caracteres");
        }
    }

    public static FindingCommentRevision create(
            UUID commentId,
            UUID findingId,
            UUID organizationId,
            String previousContent,
            String newContent,
            String editor,
            Instant editedAt,
            String requestId) {
        return new FindingCommentRevision(
                UUID.randomUUID(),
                commentId,
                findingId,
                organizationId,
                previousContent,
                newContent,
                editor,
                editedAt,
                requestId);
    }

    private static void validarContenido(String content, String fieldName) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(fieldName + " no puede estar vacío");
        }

        if (content.length() > FindingComment.MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException(
                    fieldName + " no puede superar los 5000 caracteres");
        }
    }
}