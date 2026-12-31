package com.securefindings.finding.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.api.error.GlobalExceptionHandler.ApiErrorResponse;
import com.securefindings.finding.application.FindingBulkSeverityService;
import com.securefindings.finding.domain.Finding;

import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/findings")
@Tag(name = "Hallazgos")
@SecurityRequirement(name = "bearerAuth")
public class FindingBulkSeverityController {

    private final FindingBulkSeverityService bulkFindingSeverityService;

    public FindingBulkSeverityController(
            FindingBulkSeverityService bulkFindingSeverityService) {
        this.bulkFindingSeverityService = bulkFindingSeverityService;
    }

    @PatchMapping(path = "/severity/bulk", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Actualizar en lote la severidad de hallazgos", description = "Actualiza entre 1 y 100 hallazgos de la organización actual de forma atómica y registra cada cambio en auditoría.")
    @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
            @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
            @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
            @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
            @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
    }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    public BulkFindingSeverityResponse updateSeverities(
            @Valid @RequestBody UpdateFindingSeveritiesRequest request) {

        List<Finding> updatedFindings = bulkFindingSeverityService.updateSeverities(
                request.findingIds(),
                request.severity());

        return BulkFindingSeverityResponse.from(
                request.severity(),
                updatedFindings);
    }
}
