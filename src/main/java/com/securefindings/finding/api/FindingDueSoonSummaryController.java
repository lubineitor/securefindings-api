package com.securefindings.finding.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.domain.FindingDueSoonSummary;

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
@RequestMapping("/api/v1/findings/due-soon/summary")
@Tag(name = "Hallazgos", description = "Operaciones para gestionar hallazgos de seguridad")
@SecurityRequirement(name = "bearerAuth")
public class FindingDueSoonSummaryController {

    private final FindingDueSoonService dueSoonService;

    public FindingDueSoonSummaryController(
            FindingDueSoonService dueSoonService) {
        this.dueSoonService = dueSoonService;
    }

    @GetMapping
    @Operation(summary = "Resumir hallazgos próximos a vencer", description = "Devuelve los recuentos por estado y severidad "
            + "de la organización actual dentro de la ventana indicada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumen recuperado"),
            @ApiResponse(responseCode = "400", description = "El rango de días no es válido"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
    })
    public FindingDueSoonSummary getSummary(
            @Parameter(description = "Días hacia delante, entre 1 y 90. Por defecto, 7", example = "7", in = ParameterIn.QUERY) @RequestParam(name = "days", defaultValue = "7") @Min(1) @Max(FindingDueSoonService.MAX_DAYS_AHEAD) int daysAhead) {

        return dueSoonService.getDueSoonSummary(daysAhead);
    }
}