package com.securefindings.finding.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingBulkAssetService;
import com.securefindings.finding.domain.Finding;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/findings")
@Tag(name = "Hallazgos")
@SecurityRequirement(name = "bearerAuth")
public class FindingBulkAssetController {

    private final FindingBulkAssetService bulkAssetService;

    public FindingBulkAssetController(FindingBulkAssetService bulkAssetService) {
        this.bulkAssetService = bulkAssetService;
    }

    @PatchMapping(path = "/asset/bulk", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Actualizar en lote los activos asociados", description = "Asocia un activo en estado ACTIVE o lo desvincula de entre 1 y 100 hallazgos de la organización actual de forma atómica")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Asociaciones actualizadas"),
            @ApiResponse(responseCode = "400", description = "La petición no es válida"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "404", description = "No se encontró uno de los hallazgos o el activo"),
            @ApiResponse(responseCode = "409", description = "El activo está archivado")
    })
    public BulkFindingAssetResponse updateAssets(
            @Valid @RequestBody UpdateFindingAssetsRequest request) {

        List<Finding> updatedFindings = bulkAssetService.updateAsset(
                request.findingIds(),
                request.assetId());

        return BulkFindingAssetResponse.from(
                request.assetId(),
                updatedFindings);
    }
}
