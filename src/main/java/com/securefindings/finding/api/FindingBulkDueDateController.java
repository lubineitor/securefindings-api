package com.securefindings.finding.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingBulkDueDateService;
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
public class FindingBulkDueDateController {

    private final FindingBulkDueDateService bulkDueDateService;

    public FindingBulkDueDateController(
            FindingBulkDueDateService bulkDueDateService) {
        this.bulkDueDateService = bulkDueDateService;
    }

    @PatchMapping(path = "/due-at/bulk", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Actualizar en lote las fechas límite", description = "Asigna o elimina de forma atómica la fecha límite de entre "
            + "1 y 100 hallazgos de la organización actual y audita "
            + "cada cambio")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fechas límite actualizadas"),
            @ApiResponse(responseCode = "400", description = "La petición no es válida"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "404", description = "No se encontró uno de los hallazgos")
    })
    public BulkFindingDueDateResponse updateDueDates(
            @Valid @RequestBody UpdateFindingDueDatesRequest request) {

        List<Finding> updatedFindings = bulkDueDateService.updateDueDates(
                request.findingIds(),
                request.dueAt());

        return BulkFindingDueDateResponse.from(
                request.dueAt(),
                updatedFindings);
    }
}
