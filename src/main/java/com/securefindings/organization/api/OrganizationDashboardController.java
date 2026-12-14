package com.securefindings.organization.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.organization.application.OrganizationDashboardService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/organizations/current")
@Tag(name = "Organizaciones")
@SecurityRequirement(name = "bearerAuth")
public class OrganizationDashboardController {

    private final OrganizationDashboardService dashboardService;

    public OrganizationDashboardController(
            OrganizationDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Consultar el panel de la organización actual", description = "Devuelve en una respuesta la organización, el inventario, "
            + "los hallazgos, los hallazgos vencidos y los próximos a vencer "
            + "durante los siguientes siete días")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Panel recuperado correctamente"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos o su organización no está activa")
    })
    public OrganizationDashboardResponse getCurrentDashboard() {
        return dashboardService.getCurrentDashboard();
    }
}