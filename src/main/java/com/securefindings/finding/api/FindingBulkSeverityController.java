package com.securefindings.finding.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingBulkSeverityService;
import com.securefindings.finding.domain.Finding;

import io.swagger.v3.oas.annotations.Operation;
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
