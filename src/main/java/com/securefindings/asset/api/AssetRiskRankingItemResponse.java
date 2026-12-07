package com.securefindings.asset.api;

import java.util.Objects;
import java.util.UUID;

import com.securefindings.asset.domain.AssetCriticality;

public record AssetRiskRankingItemResponse(
        long position,
        UUID assetId,
        String assetName,
        String assetIdentifier,
        AssetCriticality criticality,
        long openFindingCount,
        long criticalFindingCount,
        long highFindingCount,
        long mediumFindingCount,
        long lowFindingCount) {

    public AssetRiskRankingItemResponse {
        if (position < 1L) {
            throw new IllegalArgumentException(
                    "La posición del ranking debe ser mayor que cero");
        }

        Objects.requireNonNull(assetId, "El activo no puede ser nulo");
        Objects.requireNonNull(assetName, "El nombre del activo no puede ser nulo");
        Objects.requireNonNull(
                assetIdentifier,
                "El identificador del activo no puede ser nulo");
        Objects.requireNonNull(
                criticality,
                "La criticidad del activo no puede ser nula");

        if (openFindingCount < 0L
                || criticalFindingCount < 0L
                || highFindingCount < 0L
                || mediumFindingCount < 0L
                || lowFindingCount < 0L) {
            throw new IllegalArgumentException(
                    "Los recuentos del ranking no pueden ser negativos");
        }
    }
}