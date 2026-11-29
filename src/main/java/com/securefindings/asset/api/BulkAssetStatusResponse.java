package com.securefindings.asset.api;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetStatus;

public record BulkAssetStatusResponse(
        int requestedCount,
        int updatedCount,
        int unchangedCount,
        AssetStatus status,
        List<UUID> updatedAssetIds,
        List<UUID> unchangedAssetIds) {

    public BulkAssetStatusResponse {
        updatedAssetIds = List.copyOf(updatedAssetIds);
        unchangedAssetIds = List.copyOf(unchangedAssetIds);
    }

    public static BulkAssetStatusResponse from(
            List<UUID> requestedAssetIds,
            AssetStatus status,
            List<Asset> updatedAssets) {

        Objects.requireNonNull(
                requestedAssetIds,
                "La lista solicitada no puede ser nula");
        Objects.requireNonNull(
                status,
                "El estado no puede ser nulo");
        Objects.requireNonNull(
                updatedAssets,
                "La lista actualizada no puede ser nula");

        List<UUID> updatedIds = updatedAssets.stream()
                .map(asset -> Objects.requireNonNull(
                        asset,
                        "La lista contiene un activo nulo").id())
                .toList();

        Set<UUID> updatedIdSet = new HashSet<>(updatedIds);

        List<UUID> unchangedIds = requestedAssetIds.stream()
                .filter(assetId -> !updatedIdSet.contains(assetId))
                .toList();

        return new BulkAssetStatusResponse(
                requestedAssetIds.size(),
                updatedIds.size(),
                unchangedIds.size(),
                status,
                updatedIds,
                unchangedIds);
    }
}