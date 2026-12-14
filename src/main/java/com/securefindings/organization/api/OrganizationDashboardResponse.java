package com.securefindings.organization.api;

import java.util.Objects;

import com.securefindings.asset.domain.AssetSummary;
import com.securefindings.finding.domain.FindingDueSoonSummary;
import com.securefindings.finding.domain.FindingOverdueSummary;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.organization.domain.Organization;

public record OrganizationDashboardResponse(
        Organization organization,
        AssetSummary assets,
        FindingSummary findings,
        FindingOverdueSummary overdueFindings,
        FindingDueSoonSummary dueSoonFindings) {

    public OrganizationDashboardResponse {
        Objects.requireNonNull(
                organization,
                "La organización no puede ser nula");
        Objects.requireNonNull(
                assets,
                "El resumen de activos no puede ser nulo");
        Objects.requireNonNull(
                findings,
                "El resumen de hallazgos no puede ser nulo");
        Objects.requireNonNull(
                overdueFindings,
                "El resumen de hallazgos vencidos no puede ser nulo");
        Objects.requireNonNull(
                dueSoonFindings,
                "El resumen de próximos vencimientos no puede ser nulo");
    }
}