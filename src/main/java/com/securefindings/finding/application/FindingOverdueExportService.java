package com.securefindings.finding.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class FindingOverdueExportService {

    public static final int MAX_EXPORT_ROWS = 1000;

    private static final List<FindingStatus> OVERDUE_STATUSES = List.of(
            FindingStatus.OPEN,
            FindingStatus.IN_PROGRESS);

    private final FindingRepository findingRepository;
    private final OrganizationContext organizationContext;
    private final Clock clock;

    public FindingOverdueExportService(
            FindingRepository findingRepository,
            OrganizationContext organizationContext,
            Clock clock) {
        this.findingRepository = Objects.requireNonNull(findingRepository);
        this.organizationContext = Objects.requireNonNull(organizationContext);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<Finding> findForExport() {
        return findForExport(null, null);
    }

    public List<Finding> findForExport(FindingSeverity severity, UUID assetId) {
        UUID organizationId = organizationContext.currentOrganizationId();
        Instant asOf = clock.instant();
        Pageable pageable = PageRequest.of(
                0,
                MAX_EXPORT_ROWS + 1,
                Sort.by(
                        Sort.Order.asc("dueAt"),
                        Sort.Order.asc("id")));

        Page<FindingEntity> page;
        if (severity == null && assetId == null) {
            page = findingRepository.findByOrganizationIdAndDueAtLessThanEqualAndStatusIn(
                    organizationId,
                    asOf,
                    OVERDUE_STATUSES,
                    pageable);
        } else {
            page = findingRepository.findPageOverdueByOrganizationAndFilters(
                    organizationId,
                    asOf,
                    OVERDUE_STATUSES,
                    severity,
                    assetId,
                    pageable);
        }
        page = Objects.requireNonNull(page, "El repositorio devolvió una página nula");

        if (page.getTotalElements() > MAX_EXPORT_ROWS
                || page.getContent().size() > MAX_EXPORT_ROWS) {
            throw new FindingExportLimitExceededException(MAX_EXPORT_ROWS);
        }

        List<Finding> findings = new ArrayList<>(page.getContent().size());

        for (FindingEntity entity : page.getContent()) {
            findings.add(Objects.requireNonNull(
                    entity,
                    "El repositorio devolvió una entidad nula")
                    .toDomain());
        }

        return List.copyOf(findings);
    }
}
