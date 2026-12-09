package com.securefindings.finding.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class FindingDueSoonService {

        public static final int MAX_DAYS_AHEAD = 90;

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

                validateParameters(page, size, daysAhead);

                UUID organizationId = organizationContext.currentOrganizationId();
                Instant now = clock.instant();
                Instant dueAtUntil = now.plus(Duration.ofDays(daysAhead));

                Page<FindingEntity> findingPage = Objects.requireNonNull(
                                findingRepository
                                                .findByOrganizationIdAndDueAtGreaterThanAndDueAtLessThanEqualAndStatusIn(
                                                                organizationId,
                                                                now,
                                                                dueAtUntil,
                                                                OPEN_STATUSES,
                                                                PageRequest.of(
                                                                                page,
                                                                                size,
                                                                                Sort.by(
                                                                                                Sort.Order.asc("dueAt"),
                                                                                                Sort.Order.asc("id")))),
                                "El repositorio devolvió una página nula");

                return findingPage.map(entity -> Objects.requireNonNull(
                                entity,
                                "El repositorio devolvió una entidad nula")
                                .toDomain());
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

                if (daysAhead < 1 || daysAhead > MAX_DAYS_AHEAD) {
                        throw new IllegalArgumentException(
                                        "days debe estar entre 1 y " + MAX_DAYS_AHEAD);
                }
        }
}