package com.securefindings.audit.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;

public record AuditEvent(
                UUID findingId,
                UUID organizationId,
                AuditAction action,
                String actor,
                Instant occurredAt,
                String requestId,
                FindingStatus previousStatus,
                FindingStatus newStatus,
                String reason,
                FindingSeverity previousSeverity,
                FindingSeverity newSeverity,
                Instant previousDueAt,
                Instant newDueAt,
                UUID previousAssetId,
                UUID newAssetId) {

        private static final int MIN_REASON_CODE_POINTS = 10;
        private static final int MAX_REASON_CODE_POINTS = 500;

        private static final Pattern VALID_REQUEST_ID = Pattern.compile(
                        "[A-Za-z0-9][A-Za-z0-9._-]{0,63}");

        public AuditEvent {
                Objects.requireNonNull(
                                findingId,
                                "El identificador del hallazgo no puede ser nulo");
                Objects.requireNonNull(
                                organizationId,
                                "El identificador de la organización no puede ser nulo");
                Objects.requireNonNull(
                                action,
                                "La acción no puede ser nula");
                Objects.requireNonNull(
                                actor,
                                "El actor no puede ser nulo");
                Objects.requireNonNull(
                                occurredAt,
                                "La fecha del evento no puede ser nula");

                reason = normalizeReason(reason);

                if (reason != null) {
                        int reasonLength = reason.codePointCount(0, reason.length());
                        if (reasonLength < MIN_REASON_CODE_POINTS
                                        || reasonLength > MAX_REASON_CODE_POINTS) {
                                throw new IllegalArgumentException(
                                                "El motivo debe tener entre 10 y 500 caracteres");
                        }
                }

                if (requestId != null
                                && !VALID_REQUEST_ID.matcher(requestId).matches()) {
                        throw new IllegalArgumentException(
                                        "El identificador de petición no tiene un formato válido");
                }

                if (action == AuditAction.STATUS_CHANGED) {
                        Objects.requireNonNull(
                                        previousStatus,
                                        "El estado anterior es obligatorio para una transición");
                        Objects.requireNonNull(
                                        newStatus,
                                        "El estado nuevo es obligatorio para una transición");

                        if (previousStatus == newStatus
                                        || !previousStatus.canTransitionTo(newStatus)) {
                                throw new IllegalArgumentException(
                                                "La transición de estado no es válida");
                        }
                        if (previousSeverity != null || newSeverity != null) {
                                throw new IllegalArgumentException(
                                                "Una transición de estado no puede incluir severidades");
                        }
                        if (previousDueAt != null || newDueAt != null) {
                                throw new IllegalArgumentException(
                                                "Una transición de estado no puede incluir fechas límite");
                        }
                        if (previousAssetId != null || newAssetId != null) {
                                throw new IllegalArgumentException(
                                                "Una transición de estado no puede incluir activos");
                        }
                } else if (action == AuditAction.SEVERITY_CHANGED) {
                        Objects.requireNonNull(
                                        previousSeverity,
                                        "La severidad anterior es obligatoria para una transición");
                        Objects.requireNonNull(
                                        newSeverity,
                                        "La nueva severidad es obligatoria para una transición");

                        if (previousSeverity == newSeverity) {
                                throw new IllegalArgumentException(
                                                "La transición de severidad debe cambiar el valor");
                        }

                        if (previousStatus != null
                                        || newStatus != null
                                        || reason != null
                                        || previousDueAt != null
                                        || newDueAt != null
                                        || previousAssetId != null
                                        || newAssetId != null) {
                                throw new IllegalArgumentException(
                                                "Una transición de severidad no puede incluir otros valores");
                        }
                } else if (action == AuditAction.DUE_DATE_CHANGED) {
                        if (Objects.equals(previousDueAt, newDueAt)) {
                                throw new IllegalArgumentException(
                                                "La transición de fecha límite debe cambiar el valor");
                        }

                        if (previousStatus != null
                                        || newStatus != null
                                        || reason != null
                                        || previousSeverity != null
                                        || newSeverity != null
                                        || previousAssetId != null
                                        || newAssetId != null) {
                                throw new IllegalArgumentException(
                                                "Una transición de fecha límite no puede incluir otros valores");
                        }
                } else if (action == AuditAction.ASSET_LINK_CHANGED) {
                        if (Objects.equals(previousAssetId, newAssetId)) {
                                throw new IllegalArgumentException(
                                                "La transición de activo asociado debe cambiar el valor");
                        }

                        if (previousStatus != null
                                        || newStatus != null
                                        || reason != null
                                        || previousSeverity != null
                                        || newSeverity != null
                                        || previousDueAt != null
                                        || newDueAt != null) {
                                throw new IllegalArgumentException(
                                                "Una transición de activo no puede incluir otros valores");
                        }
                } else if (previousStatus != null
                                || newStatus != null
                                || reason != null
                                || previousSeverity != null
                                || newSeverity != null
                                || previousDueAt != null
                                || newDueAt != null
                                || previousAssetId != null
                                || newAssetId != null) {
                        throw new IllegalArgumentException(
                                        "Solo una transición puede incluir sus valores anteriores y nuevos");
                }
        }

        /** Compatibilidad con el constructor anterior, previo a la auditoría de activos. */
        public AuditEvent(
                        UUID findingId,
                        UUID organizationId,
                        AuditAction action,
                        String actor,
                        Instant occurredAt,
                        String requestId,
                        FindingStatus previousStatus,
                        FindingStatus newStatus,
                        String reason,
                        FindingSeverity previousSeverity,
                        FindingSeverity newSeverity,
                        Instant previousDueAt,
                        Instant newDueAt) {
                this(
                                findingId,
                                organizationId,
                                action,
                                actor,
                                occurredAt,
                                requestId,
                                previousStatus,
                                newStatus,
                                reason,
                                previousSeverity,
                                newSeverity,
                                previousDueAt,
                                newDueAt,
                                null,
                                null);
        }

        public AuditEvent(
                        UUID findingId,
                        UUID organizationId,
                        AuditAction action,
                        String actor,
                        Instant occurredAt,
                        String requestId,
                        FindingStatus previousStatus,
                        FindingStatus newStatus,
                        String reason,
                        FindingSeverity previousSeverity,
                        FindingSeverity newSeverity) {
                this(
                                findingId,
                                organizationId,
                                action,
                                actor,
                                occurredAt,
                                requestId,
                                previousStatus,
                                newStatus,
                                reason,
                                previousSeverity,
                                newSeverity,
                                null,
                                null,
                                null,
                                null);
        }

        public AuditEvent(
                        UUID findingId,
                        UUID organizationId,
                        AuditAction action,
                        String actor,
                        Instant occurredAt,
                        String requestId,
                        FindingStatus previousStatus,
                        FindingStatus newStatus,
                        String reason) {
                this(
                                findingId,
                                organizationId,
                                action,
                                actor,
                                occurredAt,
                                requestId,
                                previousStatus,
                                newStatus,
                                reason,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null);
        }

        public AuditEvent(
                        UUID findingId,
                        UUID organizationId,
                        AuditAction action,
                        String actor,
                        Instant occurredAt,
                        String requestId,
                        FindingStatus previousStatus,
                        FindingStatus newStatus) {
                this(
                                findingId,
                                organizationId,
                                action,
                                actor,
                                occurredAt,
                                requestId,
                                previousStatus,
                                newStatus,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null);
        }

        public AuditEvent(
                        UUID findingId,
                        UUID organizationId,
                        AuditAction action,
                        String actor,
                        Instant occurredAt,
                        String requestId) {
                this(
                                findingId,
                                organizationId,
                                action,
                                actor,
                                occurredAt,
                                requestId,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null);
        }

        private static String normalizeReason(String reason) {
                if (reason == null) {
                        return null;
                }

                String normalized = reason.strip();
                return normalized.isEmpty() ? null : normalized;
        }
}
