package com.securefindings.finding.api;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.securefindings.finding.domain.Finding;

public record BulkFindingDueDateResponse(
        int updatedCount,
        Instant dueAt,
        List<UUID> findingIds) {

    public BulkFindingDueDateResponse {
        Objects.requireNonNull(dueAt, "La fecha límite no puede ser nula");
        findingIds = List.copyOf(
                Objects.requireNonNull(findingIds));
    }

    public static BulkFindingDueDateResponse from(
            Instant dueAt,
            List<Finding> findings) {

        Objects.requireNonNull(dueAt, "La fecha límite no puede ser nula");
        Objects.requireNonNull(findings, "La lista no puede ser nula");

        List<UUID> ids = new ArrayList<>(findings.size());

        for (Finding finding : findings) {
            Finding checkedFinding = Objects.requireNonNull(
                    finding,
                    "La lista contiene un hallazgo nulo");

            ids.add(checkedFinding.id());
        }

        return new BulkFindingDueDateResponse(
                ids.size(),
                dueAt,
                ids);
    }
}