package com.securefindings.finding.domain;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record FindingDueSoonSummary(
        Instant asOf,
        Instant dueAtUntil,
        long total,
        Map<FindingStatus, Long> byStatus,
        Map<FindingSeverity, Long> bySeverity) {

    public FindingDueSoonSummary {
        Objects.requireNonNull(asOf, "La fecha de cálculo no puede ser nula");
        Objects.requireNonNull(
                dueAtUntil,
                "La fecha final del rango no puede ser nula");

        if (dueAtUntil.isBefore(asOf)) {
            throw new IllegalArgumentException(
                    "dueAtUntil no puede ser anterior a asOf");
        }

        if (total < 0) {
            throw new IllegalArgumentException(
                    "El total no puede ser negativo");
        }

        byStatus = Map.copyOf(Objects.requireNonNull(byStatus));
        bySeverity = Map.copyOf(Objects.requireNonNull(bySeverity));
    }
}