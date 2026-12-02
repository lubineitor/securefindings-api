package com.securefindings.asset.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.asset.application.AssetRiskRankingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/assets/risk-ranking")
@Tag(name = "Activos", description = "Inventario y riesgo por organización")
@SecurityRequirement(name = "bearerAuth")
public class AssetRiskRankingController {

    private final AssetRiskRankingService rankingService;

    public AssetRiskRankingController(AssetRiskRankingService rankingService) {
        this.rankingService = rankingService;
    }

    @GetMapping
    @Operation(summary = "Consultar el ranking de riesgo de activos", description = "Ordena los activos activos por cantidad de hallazgos "
            + "abiertos, priorizando las severidades CRITICAL, HIGH, "
            + "MEDIUM y LOW")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ranking recuperado"),
            @ApiResponse(responseCode = "400", description = "La paginación no es válida"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "Rol no autorizado")
    })
    public AssetRiskRankingResponse findPage(
            @Parameter(description = "Número de página. Empieza en 0", in = ParameterIn.QUERY) @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,

            @Parameter(description = "Elementos por página. Entre 1 y 100", in = ParameterIn.QUERY) @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {

        return rankingService.findPage(page, size);
    }
}