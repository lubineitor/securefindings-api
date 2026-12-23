package com.securefindings.finding.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;

public record BulkFindingSeverityResponse(
        int updatedCount,
        FindingSeverity severity,
        List<UUID> findingIds) {

    public BulkFindingSeverityResponse {
        findingIds = List.copyOf(findingIds);
    }

    public static BulkFindingSeverityResponse from(
            FindingSeverity severity,
            List<Finding> findings) {

        Objects.requireNonNull(severity, "La severidad no puede ser nula");
        Objects.requireNonNull(findings, "La lista de hallazgos no puede ser nula");

        List<UUID> ids = new ArrayList<>(findings.size());

        for (Finding finding : findings) {
            Finding checkedFinding = Objects.requireNonNull(
                    finding,
                    "La lista contiene un hallazgo nulo");

            ids.add(checkedFinding.id());
        }

        return new BulkFindingSeverityResponse(
                ids.size(),
                severity,
                ids);
    }
}
