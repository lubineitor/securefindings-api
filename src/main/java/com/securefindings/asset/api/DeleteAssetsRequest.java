package com.securefindings.asset.api;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DeleteAssetsRequest(
        @NotNull(message = "La lista de activos es obligatoria")
        @Size(min = 1, max = 100, message = "La lista debe contener entre 1 y 100 activos")
        List<@NotNull(message = "El identificador del activo no puede ser nulo") UUID> assetIds) {
}
