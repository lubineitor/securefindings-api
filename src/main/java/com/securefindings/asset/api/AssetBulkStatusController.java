package com.securefindings.asset.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.api.error.GlobalExceptionHandler.ApiErrorResponse;
import com.securefindings.asset.application.AssetBulkStatusService;
import com.securefindings.asset.domain.Asset;

import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/assets")
@Tag(name = "Activos", description = "Inventario de activos por organización")
@SecurityRequirement(name = "bearerAuth")
public class AssetBulkStatusController {

    private final AssetBulkStatusService assetBulkStatusService;

    public AssetBulkStatusController(
            AssetBulkStatusService assetBulkStatusService) {
        this.assetBulkStatusService = assetBulkStatusService;
    }

    @PatchMapping(path = "/status/bulk", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Actualizar en lote el estado de activos", description = "Actualiza de forma atómica entre 1 y 100 activos de la organización actual. Registra un evento de auditoría por cada activo modificado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estados actualizados"),
            @ApiResponse(responseCode = "400", description = "La lista o el estado no son válidos"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "404", description = "Uno o más activos no existen en la organización actual"),
            @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                    @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                    @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                    @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                    @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
            }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public BulkAssetStatusResponse updateStatuses(
            @Valid @RequestBody UpdateAssetStatusesRequest request) {

        List<Asset> updatedAssets = assetBulkStatusService.updateStatuses(
                request.assetIds(),
                request.status());

        return BulkAssetStatusResponse.from(
                request.assetIds(),
                request.status(),
                updatedAssets);
    }
}