package com.securefindings.finding.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.domain.FindingSeverity;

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
@RequestMapping("/api/v1/findings/due-soon")
@Tag(name = "Hallazgos", description = "Operaciones para gestionar hallazgos de seguridad")
@SecurityRequirement(name = "bearerAuth")
public class FindingDueSoonController {

        private final FindingDueSoonService dueSoonService;

        public FindingDueSoonController(FindingDueSoonService dueSoonService) {
                this.dueSoonService = dueSoonService;
        }

        @GetMapping
        @Operation(summary = "Consultar hallazgos próximos a vencer", description = "Devuelve hallazgos abiertos o en curso de la organización actual "
                        + "con fecha límite dentro del número de días indicado. "
                        + "Permite filtrar por severidad y activo.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Hallazgos recuperados"),
                        @ApiResponse(responseCode = "400", description = "Los parámetros no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
        })
        public FindingPageResponse findDueSoon(
                        @Parameter(description = "Días hacia delante, entre 1 y 90. Por defecto, 7", example = "7", in = ParameterIn.QUERY) @RequestParam(name = "days", defaultValue = "7") @Min(1) @Max(FindingDueSoonService.MAX_DAYS_AHEAD) int daysAhead,

                        @Parameter(description = "Número de página. Empieza en 0", example = "0", in = ParameterIn.QUERY) @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,

                        @Parameter(description = "Elementos por página, entre 1 y 100", example = "20", in = ParameterIn.QUERY) @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,

                        @Parameter(description = "Filtra por severidad", example = "HIGH", in = ParameterIn.QUERY) @RequestParam(name = "severity", required = false) FindingSeverity severity,

                        @Parameter(description = "Filtra por identificador de activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

                if (severity == null && assetId == null) {
                        return FindingPageResponse.from(
                                        dueSoonService.findDueSoon(page, size, daysAhead));
                }

                return FindingPageResponse.from(
                                dueSoonService.findDueSoon(
                                                page,
                                                size,
                                                daysAhead,
                                                severity,
                                                assetId));
        }
}