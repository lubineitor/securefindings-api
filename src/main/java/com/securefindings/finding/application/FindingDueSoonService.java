package com.securefindings.finding.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingDueSoonSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class FindingDueSoonService {

        public static final int MAX_DAYS_AHEAD = 90;
        public static final int MAX_EXPORT_ROWS = 1_000;

        private static final int MAX_PAGE_SIZE = 100;

        private static final List<FindingStatus> OPEN_STATUSES = List.of(
                        FindingStatus.OPEN,
                        FindingStatus.IN_PROGRESS);

        private final FindingRepository findingRepository;
        private final OrganizationContext organizationContext;
        private final Clock clock;

        public FindingDueSoonService(
                        FindingRepository findingRepository,
                        OrganizationContext organizationContext,
                        Clock clock) {
                this.findingRepository = Objects.requireNonNull(findingRepository);
                this.organizationContext = Objects.requireNonNull(organizationContext);
                this.clock = Objects.requireNonNull(clock);
        }

        public Page<Finding> findDueSoon(
                        int page,
                        int size,
                        int daysAhead) {
                return findDueSoon(page, size, daysAhead, null, null);
        }

        public Page<Finding> findDueSoon(
                        int page,
                        int size,
                        int daysAhead,
                        FindingSeverity severity,
                        UUID assetId) {
                validateParameters(page, size, daysAhead);

                Page<FindingEntity> findingPage;

                if (severity == null && assetId == null) {
                        findingPage = findPageByDueDate(page, size, daysAhead);
                } else {
                        findingPage = findPageByDueDateAndFilters(
                                        page,
                                        size,
                                        daysAhead,
                                        severity,
                                        assetId);
                }

                return findingPage.map(entity -> Objects.requireNonNull(
                                entity,
                                "El repositorio devolvió una entidad nula")
                                .toDomain());
        }

        public List<Finding> findForExport(int daysAhead) {
                return findForExport(daysAhead, null, null);
        }

        public List<Finding> findForExport(
                        int daysAhead,
                        FindingSeverity severity,
                        UUID assetId) {
                validateDaysAhead(daysAhead);

                Page<FindingEntity> findingPage = severity == null && assetId == null
                                ? findPageByDueDate(
                                                0,
                                                MAX_EXPORT_ROWS + 1,
                                                daysAhead)
                                : findPageByDueDateAndFilters(
                                                0,
                                                MAX_EXPORT_ROWS + 1,
                                                daysAhead,
                                                severity,
                                                assetId);

                if (findingPage.getTotalElements() > MAX_EXPORT_ROWS
                                || findingPage.getContent().size() > MAX_EXPORT_ROWS) {
                        throw new FindingExportLimitExceededException(MAX_EXPORT_ROWS);
                }

                List<Finding> findings = new ArrayList<>(findingPage.getContent().size());

                for (int index = 0; index < findingPage.getContent().size(); index++) {
                        FindingEntity entity = Objects.requireNonNull(
                                        findingPage.getContent().get(index),
                                        "El repositorio devolvió una entidad nula");

                        findings.add(entity.toDomain());
                }

                return List.copyOf(findings);
        }

        public FindingDueSoonSummary getDueSoonSummary(int daysAhead) {
                validateDaysAhead(daysAhead);

                UUID organizationId = organizationContext.currentOrganizationId();
                Instant asOf = clock.instant();
                Instant dueAtUntil = asOf.plus(Duration.ofDays(daysAhead));

                List<FindingRepository.DueSoonCountProjection> counts = Objects.requireNonNull(
                                findingRepository.countDueSoonByOrganizationAndStatuses(
                                                organizationId,
                                                asOf,
                                                dueAtUntil,
                                                OPEN_STATUSES),
                                "El repositorio devolvió una lista de recuentos nula");

                Map<FindingStatus, Long> byStatus = new EnumMap<>(FindingStatus.class);

                for (FindingStatus status : FindingStatus.values()) {
                        byStatus.put(status, 0L);
                }

                Map<FindingSeverity, Long> bySeverity = new EnumMap<>(FindingSeverity.class);

                for (FindingSeverity severity : FindingSeverity.values()) {
                        bySeverity.put(severity, 0L);
                }

                long total = 0L;

                for (FindingRepository.DueSoonCountProjection count : counts) {
                        FindingRepository.DueSoonCountProjection requiredCount = Objects.requireNonNull(
                                        count,
                                        "El repositorio devolvió un recuento nulo");

                        FindingStatus status = Objects.requireNonNull(
                                        requiredCount.getStatus(),
                                        "El estado del recuento no puede ser nulo");

                        FindingSeverity severity = Objects.requireNonNull(
                                        requiredCount.getSeverity(),
                                        "La severidad del recuento no puede ser nula");

                        Long value = Objects.requireNonNull(
                                        requiredCount.getTotal(),
                                        "El valor del recuento no puede ser nulo");

                        Long currentStatusCount = Objects.requireNonNull(
                                        byStatus.get(status),
                                        "No existe el estado del recuento");

                        Long currentSeverityCount = Objects.requireNonNull(
                                        bySeverity.get(severity),
                                        "No existe la severidad del recuento");

                        byStatus.put(status, currentStatusCount + value);
                        bySeverity.put(severity, currentSeverityCount + value);
                        total += value;
                }

                return new FindingDueSoonSummary(
                                asOf,
                                dueAtUntil,
                                total,
                                byStatus,
                                bySeverity);
        }

        private Page<FindingEntity> findPageByDueDate(
                        int page,
                        int size,
                        int daysAhead) {
                UUID organizationId = organizationContext.currentOrganizationId();
                Instant now = clock.instant();
                Instant dueAtUntil = now.plus(Duration.ofDays(daysAhead));

                return Objects.requireNonNull(
                                findingRepository
                                                .findByOrganizationIdAndDueAtGreaterThanAndDueAtLessThanEqualAndStatusIn(
                                                                organizationId,
                                                                now,
                                                                dueAtUntil,
                                                                OPEN_STATUSES,
                                                                createPageRequest(page, size)),
                                "El repositorio devolvió una página nula");
        }

        private Page<FindingEntity> findPageByDueDateAndFilters(
                        int page,
                        int size,
                        int daysAhead,
                        FindingSeverity severity,
                        UUID assetId) {
                UUID organizationId = organizationContext.currentOrganizationId();
                Instant now = clock.instant();
                Instant dueAtUntil = now.plus(Duration.ofDays(daysAhead));

                return Objects.requireNonNull(
                                findingRepository.findPageDueSoonByOrganizationAndFilters(
                                                organizationId,
                                                now,
                                                dueAtUntil,
                                                OPEN_STATUSES,
                                                severity,
                                                assetId,
                                                createPageRequest(page, size)),
                                "El repositorio devolvió una página nula");
        }

        private PageRequest createPageRequest(int page, int size) {
                return PageRequest.of(
                                page,
                                size,
                                Sort.by(
                                                Sort.Order.asc("dueAt"),
                                                Sort.Order.asc("id")));
        }

        private void validateParameters(
                        int page,
                        int size,
                        int daysAhead) {
                if (page < 0) {
                        throw new IllegalArgumentException(
                                        "page debe ser mayor o igual a 0");
                }

                if (size < 1 || size > MAX_PAGE_SIZE) {
                        throw new IllegalArgumentException(
                                        "size debe estar entre 1 y " + MAX_PAGE_SIZE);
                }

                validateDaysAhead(daysAhead);
        }

        private void validateDaysAhead(int daysAhead) {
                if (daysAhead < 1 || daysAhead > MAX_DAYS_AHEAD) {
                        throw new IllegalArgumentException(
                                        "days debe estar entre 1 y " + MAX_DAYS_AHEAD);
                }
        }
}
