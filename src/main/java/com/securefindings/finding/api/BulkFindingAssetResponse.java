package com.securefindings.finding.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.securefindings.finding.domain.Finding;

import io.swagger.v3.oas.annotations.media.Schema;

public record BulkFindingAssetResponse(
        int updatedCount,
        @Schema(description = "UUID del activo asociado o null cuando se ha desvinculado", nullable = true)
        UUID assetId,
        List<UUID> findingIds) {

    public BulkFindingAssetResponse {
        findingIds = List.copyOf(Objects.requireNonNull(findingIds));
    }

    public static BulkFindingAssetResponse from(
            UUID assetId,
            List<Finding> findings) {

        Objects.requireNonNull(findings, "La lista de hallazgos no puede ser nula");

        List<UUID> ids = new ArrayList<>(findings.size());
        for (Finding finding : findings) {
            ids.add(Objects.requireNonNull(
                    finding,
                    "La lista contiene un hallazgo nulo").id());
        }

        return new BulkFindingAssetResponse(ids.size(), assetId, ids);
    }
}
