package com.securefindings.asset.api;

import java.util.List;
import java.util.UUID;

import com.securefindings.asset.domain.AssetStatus;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAssetStatusesRequest(

        @NotEmpty(message = "Debe indicar al menos un activo") @Size(max = 100, message = "No se pueden actualizar más de 100 activos") List<@NotNull(message = "Los identificadores no pueden ser nulos") UUID> assetIds,

        @NotNull(message = "El estado es obligatorio") AssetStatus status) {
}