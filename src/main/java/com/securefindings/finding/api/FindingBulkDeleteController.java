package com.securefindings.finding.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.finding.application.FindingBulkDeleteService;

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
public class FindingBulkDeleteController {

    private final FindingBulkDeleteService bulkDeleteService;

    public FindingBulkDeleteController(FindingBulkDeleteService bulkDeleteService) {
        this.bulkDeleteService = bulkDeleteService;
    }

    @DeleteMapping(path = "/bulk", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Eliminar hallazgos en lote",
            description = "Comprueba la organización de entre 1 y 100 hallazgos, elimina el lote de forma atómica y conserva sus eventos de auditoría")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Hallazgos eliminados"),
            @ApiResponse(responseCode = "400", description = "La petición no es válida"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "Solo un usuario ADMIN puede eliminar hallazgos"),
            @ApiResponse(responseCode = "404", description = "No se encontró uno de los hallazgos en la organización actual")
    })
    public BulkFindingDeleteResponse deleteFindings(
            @Valid @RequestBody DeleteFindingsRequest request) {

        List<UUID> deletedIds = bulkDeleteService.delete(request.findingIds());
        return BulkFindingDeleteResponse.from(deletedIds);
    }
}
