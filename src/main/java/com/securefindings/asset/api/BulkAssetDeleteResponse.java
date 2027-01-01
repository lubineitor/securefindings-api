package com.securefindings.asset.api;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record BulkAssetDeleteResponse(
        int deletedCount,
        List<UUID> assetIds) {

    public BulkAssetDeleteResponse {
        assetIds = List.copyOf(
                Objects.requireNonNull(assetIds, "La lista de activos no puede ser nula"));
        if (deletedCount != assetIds.size()) {
            throw new IllegalArgumentException(
                    "El número de activos eliminados debe coincidir con la lista devuelta");
        }
    }

    public static BulkAssetDeleteResponse from(List<UUID> assetIds) {
        Objects.requireNonNull(assetIds, "La lista de activos no puede ser nula");
        return new BulkAssetDeleteResponse(assetIds.size(), assetIds);
    }
}
