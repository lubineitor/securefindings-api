package com.securefindings.finding.api;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record BulkFindingDeleteResponse(
        int deletedCount,
        List<UUID> findingIds) {

    public BulkFindingDeleteResponse {
        findingIds = List.copyOf(
                Objects.requireNonNull(findingIds, "La lista de hallazgos no puede ser nula"));
        if (deletedCount != findingIds.size()) {
            throw new IllegalArgumentException(
                    "El número de hallazgos eliminados debe coincidir con la lista devuelta");
        }
    }

    public static BulkFindingDeleteResponse from(List<UUID> findingIds) {
        Objects.requireNonNull(findingIds, "La lista de hallazgos no puede ser nula");
        return new BulkFindingDeleteResponse(findingIds.size(), findingIds);
    }
}
