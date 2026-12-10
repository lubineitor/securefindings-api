package com.securefindings.organization.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetSummary;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.FindingDueSoonSummary;
import com.securefindings.finding.domain.FindingOverdueSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.organization.api.OrganizationDashboardResponse;
import com.securefindings.organization.domain.Organization;
import com.securefindings.organization.domain.OrganizationStatus;

@ExtendWith(MockitoExtension.class)
class OrganizationDashboardServiceTest {

        @Mock
        private OrganizationService organizationService;

        @Mock
        private AssetService assetService;

        @Mock
        private FindingService findingService;

        @Mock
        private FindingDueSoonService findingDueSoonService;

        private OrganizationDashboardService dashboardService;

        @BeforeEach
        void setUp() {
                dashboardService = new OrganizationDashboardService(
                                organizationService,
                                assetService,
                                findingService,
                                findingDueSoonService);
        }

        @Test
        void deberiaCombinarLosResumenesDeLaOrganizacionActual() {
                Organization organization = new Organization(
                                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                                "SecureFindings",
                                "securefindings",
                                Instant.parse("2026-01-01T10:00:00Z"),
                                OrganizationStatus.ACTIVE);

                AssetSummary assetSummary = new AssetSummary(
                                5,
                                Map.of(
                                                AssetStatus.ACTIVE, 4L,
                                                AssetStatus.ARCHIVED, 1L),
                                Map.of(AssetType.API, 2L),
                                Map.of(AssetEnvironment.PRODUCTION, 3L),
                                Map.of(AssetCriticality.HIGH, 2L));

                FindingSummary findingSummary = new FindingSummary(
                                10,
                                Map.of(FindingStatus.OPEN, 7L),
                                Map.of(FindingSeverity.HIGH, 5L));

                FindingOverdueSummary overdueSummary = new FindingOverdueSummary(
                                Instant.parse("2026-12-01T10:00:00Z"),
                                2,
                                Map.of(FindingStatus.OPEN, 2L),
                                Map.of(FindingSeverity.CRITICAL, 2L));

                Instant dueSoonAsOf = Instant.parse("2026-12-01T10:00:00Z");
                FindingDueSoonSummary dueSoonSummary = new FindingDueSoonSummary(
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

                when(organizationService.getCurrentOrganization())
                                .thenReturn(organization);
                when(assetService.getSummary())
                                .thenReturn(assetSummary);
                when(findingService.getSummary())
                                .thenReturn(findingSummary);
                when(findingService.getOverdueSummary())
                                .thenReturn(overdueSummary);
                when(findingDueSoonService.getDueSoonSummary(7))
                                .thenReturn(dueSoonSummary);

                OrganizationDashboardResponse response = dashboardService.getCurrentDashboard();

                assertEquals(organization, response.organization());
                assertEquals(assetSummary, response.assets());
                assertEquals(findingSummary, response.findings());
                assertEquals(overdueSummary, response.overdueFindings());
                assertEquals(dueSoonSummary, response.dueSoonFindings());

                verify(organizationService).getCurrentOrganization();
                verify(assetService).getSummary();
                verify(findingService).getSummary();
                verify(findingService).getOverdueSummary();
                verify(findingDueSoonService).getDueSoonSummary(7);
        }
}