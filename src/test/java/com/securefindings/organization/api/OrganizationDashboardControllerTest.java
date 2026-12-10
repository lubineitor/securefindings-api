package com.securefindings.organization.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetSummary;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.finding.domain.FindingDueSoonSummary;
import com.securefindings.finding.domain.FindingOverdueSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.organization.application.OrganizationDashboardService;
import com.securefindings.organization.domain.Organization;
import com.securefindings.organization.domain.OrganizationStatus;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = OrganizationDashboardController.class)
@Import({
                SecurityConfig.class,
                GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class OrganizationDashboardControllerTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "11111111-1111-1111-1111-111111111111");

        @Autowired
        private WebApplicationContext context;

        @MockitoBean
        private OrganizationDashboardService dashboardService;

        private MockMvc mockMvc;

        @BeforeEach
        void configureMockMvc() {
                mockMvc = MockMvcBuilders
                                .webAppContextSetup(context)
                                .apply(springSecurity())
                                .build();
        }

        @Test
        void deberiaDevolverElPanelAgregadoParaAnalyst() throws Exception {
                when(dashboardService.getCurrentDashboard())
                                .thenReturn(sampleDashboard());

                mockMvc.perform(get("/api/v1/organizations/current/dashboard"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.organization.id")
                                                .value(ORGANIZATION_ID.toString()))
                                .andExpect(jsonPath("$.organization.status").value("ACTIVE"))
                                .andExpect(jsonPath("$.assets.total").value(5))
                                .andExpect(jsonPath("$.assets.byStatus.ACTIVE").value(4))
                                .andExpect(jsonPath("$.findings.total").value(10))
                                .andExpect(jsonPath("$.findings.bySeverity.HIGH").value(5))
                                .andExpect(jsonPath("$.overdueFindings.total").value(2))
                                .andExpect(jsonPath("$.overdueFindings.asOf")
                                                .value("2026-12-01T10:00:00Z"))
                                .andExpect(jsonPath("$.dueSoonFindings.total").value(3))
                                .andExpect(jsonPath("$.dueSoonFindings.asOf")
                                                .value("2026-12-01T10:00:00Z"))
                                .andExpect(jsonPath("$.dueSoonFindings.byStatus.OPEN")
                                                .value(2))
                                .andExpect(jsonPath(
                                                "$.dueSoonFindings.bySeverity.HIGH").value(2));

                verify(dashboardService).getCurrentDashboard();
        }

        @Test
        @WithMockUser(username = "admin", roles = "ADMIN")
        void deberiaPermitirElPanelAlRolAdmin() throws Exception {
                when(dashboardService.getCurrentDashboard())
                                .thenReturn(sampleDashboard());

                mockMvc.perform(get("/api/v1/organizations/current/dashboard"))
                                .andExpect(status().isOk());

                verify(dashboardService).getCurrentDashboard();
        }

        @Test
        @WithMockUser(username = "metrics", roles = "METRICS_READER")
        void deberiaRechazarOtrosRoles() throws Exception {
                mockMvc.perform(get("/api/v1/organizations/current/dashboard"))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(dashboardService);
        }

        private OrganizationDashboardResponse sampleDashboard() {
                Organization organization = new Organization(
                                ORGANIZATION_ID,
                                "SecureFindings",
                                "securefindings",
                                Instant.parse("2026-01-01T10:00:00Z"),
                                OrganizationStatus.ACTIVE);

                AssetSummary assets = new AssetSummary(
                                5,
                                Map.of(
                                                AssetStatus.ACTIVE, 4L,
                                                AssetStatus.ARCHIVED, 1L),
                                Map.of(AssetType.API, 2L),
                                Map.of(AssetEnvironment.PRODUCTION, 3L),
                                Map.of(AssetCriticality.HIGH, 2L));

                FindingSummary findings = new FindingSummary(
                                10,
                                Map.of(FindingStatus.OPEN, 7L),
                                Map.of(FindingSeverity.HIGH, 5L));

                FindingOverdueSummary overdueFindings = new FindingOverdueSummary(
                                Instant.parse("2026-12-01T10:00:00Z"),
                                2,
                                Map.of(FindingStatus.OPEN, 2L),
                                Map.of(FindingSeverity.CRITICAL, 2L));

                Instant dueSoonAsOf = Instant.parse("2026-12-01T10:00:00Z");
                FindingDueSoonSummary dueSoonFindings = new FindingDueSoonSummary(
                                dueSoonAsOf,
                                dueSoonAsOf.plusSeconds(7L * 24 * 60 * 60),
                                3,
                                Map.of(
                                                FindingStatus.OPEN, 2L,
                                                FindingStatus.IN_PROGRESS, 1L,
                                                FindingStatus.RESOLVED, 0L,
                                                FindingStatus.FALSE_POSITIVE, 0L),
                                Map.of(
                                                FindingSeverity.LOW, 0L,
                                                FindingSeverity.MEDIUM, 1L,
                                                FindingSeverity.HIGH, 2L,
                                                FindingSeverity.CRITICAL, 0L));

                return new OrganizationDashboardResponse(
                                organization,
                                assets,
                                findings,
                                overdueFindings,
                                dueSoonFindings);
        }
}