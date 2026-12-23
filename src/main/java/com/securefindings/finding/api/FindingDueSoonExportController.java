package com.securefindings.finding.api;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.domain.Finding;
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
public class FindingDueSoonExportController {

    private final FindingDueSoonService dueSoonService;
    private final FindingCsvExporter csvExporter;

    public FindingDueSoonExportController(
            FindingDueSoonService dueSoonService,
            FindingCsvExporter csvExporter) {
        this.dueSoonService = dueSoonService;
        this.csvExporter = csvExporter;
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Exportar próximos vencimientos a CSV", description = "Exporta hallazgos abiertos o en curso de la organización actual "
            + "dentro del rango indicado, con filtros opcionales por severidad y activo. La descarga está limitada a 1.000 filas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo CSV generado"),
            @ApiResponse(responseCode = "400", description = "El rango de días o los filtros no son válidos"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "413", description = "La exportación supera el límite de filas"),
            @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
    })
    public ResponseEntity<byte[]> exportCsv(
            @Parameter(description = "Días hacia delante, entre 1 y 90. Por defecto, 7", example = "7", in = ParameterIn.QUERY) @RequestParam(name = "days", defaultValue = "7") @Min(1) @Max(FindingDueSoonService.MAX_DAYS_AHEAD) int daysAhead,
            @Parameter(description = "Filtra por severidad", example = "HIGH", in = ParameterIn.QUERY) @RequestParam(name = "severity", required = false) FindingSeverity severity,
            @Parameter(description = "Filtra por identificador de activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

        List<Finding> findings = severity == null && assetId == null
                ? dueSoonService.findForExport(daysAhead)
                : dueSoonService.findForExport(daysAhead, severity, assetId);
        byte[] csv = csvExporter.toCsv(findings)
                .getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"securefindings-due-soon-findings.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(csv);
    }
}
