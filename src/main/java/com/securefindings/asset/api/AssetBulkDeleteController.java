package com.securefindings.asset.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.api.error.GlobalExceptionHandler.ApiErrorResponse;
import com.securefindings.asset.application.AssetBulkDeleteService;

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
public class AssetBulkDeleteController {

    private final AssetBulkDeleteService assetBulkDeleteService;

    public AssetBulkDeleteController(
            AssetBulkDeleteService assetBulkDeleteService) {
        this.assetBulkDeleteService = assetBulkDeleteService;
    }

    @DeleteMapping(path = "/bulk", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Eliminar activos en lote",
            description = "Elimina de forma atómica entre 1 y 100 activos de la organización actual que no tengan hallazgos asociados. Registra un evento de auditoría por cada activo eliminado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activos eliminados"),
            @ApiResponse(responseCode = "400", description = "La lista de identificadores no es válida"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "Solo un usuario ADMIN puede eliminar activos"),
            @ApiResponse(responseCode = "404", description = "Uno o más activos no existen en la organización actual"),
            @ApiResponse(responseCode = "409", description = "Uno o más activos tienen hallazgos asociados"),
            @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                    @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                    @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                    @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                    @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
            }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public BulkAssetDeleteResponse deleteAssets(
            @Valid @RequestBody DeleteAssetsRequest request) {

        List<UUID> deletedIds = assetBulkDeleteService.delete(request.assetIds());
        return BulkAssetDeleteResponse.from(deletedIds);
    }
}
