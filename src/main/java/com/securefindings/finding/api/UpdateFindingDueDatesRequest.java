package com.securefindings.finding.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.securefindings.finding.application.FindingBulkDueDateService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateFindingDueDatesRequest(
        @NotNull(message = "La lista de hallazgos es obligatoria") @Size(min = 1, max = FindingBulkDueDateService.MAX_ITEMS, message = "La lista debe contener entre 1 y 100 hallazgos") List<@NotNull(message = "El identificador del hallazgo no puede ser nulo") UUID> findingIds,

        @JsonProperty(value = "dueAt", required = true)
        @Schema(description = "Instante ISO-8601 o null para eliminar la fecha límite", nullable = true) Instant dueAt) {
}
