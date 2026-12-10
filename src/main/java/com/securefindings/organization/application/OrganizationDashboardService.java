package com.securefindings.organization.application;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.application.AssetService;
import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.application.FindingService;
import com.securefindings.organization.api.OrganizationDashboardResponse;

@Service
@Transactional(readOnly = true)
public class OrganizationDashboardService {

    private static final int DUE_SOON_DAYS = 7;

    private final OrganizationService organizationService;
    private final AssetService assetService;
    private final FindingService findingService;
    private final FindingDueSoonService findingDueSoonService;

    public OrganizationDashboardService(
            OrganizationService organizationService,
            AssetService assetService,
            FindingService findingService,
            FindingDueSoonService findingDueSoonService) {

        this.organizationService = Objects.requireNonNull(organizationService);
        this.assetService = Objects.requireNonNull(assetService);
        this.findingService = Objects.requireNonNull(findingService);
        this.findingDueSoonService = Objects.requireNonNull(findingDueSoonService);
    }

    public OrganizationDashboardResponse getCurrentDashboard() {
        return new OrganizationDashboardResponse(
                organizationService.getCurrentOrganization(),
                assetService.getSummary(),
                findingService.getSummary(),
                findingService.getOverdueSummary(),
                findingDueSoonService.getDueSoonSummary(DUE_SOON_DAYS));
    }
}