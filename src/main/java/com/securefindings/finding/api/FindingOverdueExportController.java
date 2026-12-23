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

import com.securefindings.finding.application.FindingOverdueExportService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/findings/overdue")
@Tag(name = "Hallazgos", description = "Operaciones para gestionar hallazgos de seguridad")
@SecurityRequirement(name = "bearerAuth")
public class FindingOverdueExportController {

    private final FindingOverdueExportService exportService;
    private final FindingCsvExporter csvExporter;

    public FindingOverdueExportController(
            FindingOverdueExportService exportService,
            FindingCsvExporter csvExporter) {
        this.exportService = exportService;
        this.csvExporter = csvExporter;
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Exportar hallazgos vencidos a CSV", description = "Exporta los hallazgos vencidos de la organización actual "
            + "en orden de fecha límite, con filtros opcionales por severidad y activo. La descarga está limitada a 1.000 filas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo CSV generado"),
            @ApiResponse(responseCode = "400", description = "Los filtros no son válidos"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "413", description = "La exportación supera el límite de filas")
    })
    public ResponseEntity<byte[]> exportCsv(
            @Parameter(description = "Filtra por severidad", example = "HIGH", in = ParameterIn.QUERY) @RequestParam(name = "severity", required = false) FindingSeverity severity,
            @Parameter(description = "Filtra por identificador de activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {
        List<Finding> findings = severity == null && assetId == null
                ? exportService.findForExport()
                : exportService.findForExport(severity, assetId);
        byte[] csv = csvExporter.toCsv(findings).getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"securefindings-overdue-findings.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(csv);
    }
}
