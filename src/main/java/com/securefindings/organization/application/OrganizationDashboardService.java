package com.securefindings.organization.application;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.application.AssetService;
import com.securefindings.finding.application.FindingService;
import com.securefindings.organization.api.OrganizationDashboardResponse;

@Service
@Transactional(readOnly = true)
public class OrganizationDashboardService {

    private final OrganizationService organizationService;
    private final AssetService assetService;
    private final FindingService findingService;

    public OrganizationDashboardService(
            OrganizationService organizationService,
            AssetService assetService,
            FindingService findingService) {

        this.organizationService = Objects.requireNonNull(organizationService);
        this.assetService = Objects.requireNonNull(assetService);
        this.findingService = Objects.requireNonNull(findingService);
    }

    public OrganizationDashboardResponse getCurrentDashboard() {
        return new OrganizationDashboardResponse(
                organizationService.getCurrentOrganization(),
                assetService.getSummary(),
                findingService.getSummary(),
                findingService.getOverdueSummary());
    }
}