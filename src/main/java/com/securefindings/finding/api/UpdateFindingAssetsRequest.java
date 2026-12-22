package com.securefindings.finding.api;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.securefindings.finding.application.FindingBulkAssetService;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateFindingAssetsRequest(
        @NotNull(message = "La lista de hallazgos es obligatoria")
        @Size(min = 1, max = FindingBulkAssetService.MAX_ITEMS, message = "La lista debe contener entre 1 y 100 hallazgos")
        List<@NotNull(message = "El identificador del hallazgo no puede ser nulo") UUID> findingIds,

        @JsonProperty(value = "assetId", required = true)
        @Schema(description = "UUID de un activo ACTIVE o null para desvincular los hallazgos", nullable = true)
        UUID assetId) {
}
