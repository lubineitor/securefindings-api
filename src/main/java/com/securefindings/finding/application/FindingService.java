package com.securefindings.finding.application;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.application.AssetArchivedException;
import com.securefindings.asset.application.AssetNotFoundException;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.audit.application.AuditService;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.finding.api.FindingSortDirection;
import com.securefindings.finding.api.FindingSortField;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingOverdueSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.finding.domain.FindingTrend;
import com.securefindings.finding.domain.FindingTrendInterval;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class FindingService {

        private static final String SYSTEM_ACTOR = "system";
        private static final Duration MAX_TREND_RANGE = Duration.ofDays(366);
        public static final int MAX_BULK_STATUS_ITEMS = 100;

        public static final int MAX_EXPORT_ROWS = 1_000;

        private final FindingRepository findingRepository;
        private final AssetRepository assetRepository;
        private final AuditService auditService;
        private final OrganizationContext organizationContext;

        public FindingService(
                        FindingRepository findingRepository,
                        AssetRepository assetRepository,
                        AuditService auditService,
                        OrganizationContext organizationContext) {

                this.findingRepository = Objects.requireNonNull(findingRepository);
                this.assetRepository = Objects.requireNonNull(assetRepository);
                this.auditService = Objects.requireNonNull(auditService);
                this.organizationContext = Objects.requireNonNull(organizationContext);
        }

        public FindingSummary getSummary() {
                return getSummary(null, null, null);
        }

        public FindingSummary getSummary(
                        Instant createdFrom,
                        Instant createdTo) {

                return getSummary(createdFrom, createdTo, null);
        }

        public FindingSummary getSummary(
                        Instant createdFrom,
                        Instant createdTo,
                        UUID assetId) {

                if (createdFrom != null
                                && createdTo != null
                                && createdFrom.isAfter(createdTo)) {
                        throw new IllegalArgumentException(
                                        "createdFrom no puede ser posterior a createdTo");
                }

                UUID organizationId = organizationContext.currentOrganizationId();

                List<FindingRepository.StatusCountProjection> statusCounts = assetId == null
                                ? findingRepository.countStatusesByOrganization(
                                                organizationId,
                                                createdFrom,
                                                createdTo)
                                : findingRepository.countStatusesByOrganizationAndAssetId(
                                                organizationId,
                                                assetId,
                                                createdFrom,
                                                createdTo);

                List<FindingRepository.SeverityCountProjection> severityCounts = assetId == null
                                ? findingRepository.countSeveritiesByOrganization(
                                                organizationId,
                                                createdFrom,
                                                createdTo)
                                : findingRepository.countSeveritiesByOrganizationAndAssetId(
                                                organizationId,
                                                assetId,
                                                createdFrom,
                                                createdTo);

                Map<FindingStatus, Long> byStatus = new EnumMap<>(FindingStatus.class);

                for (FindingStatus status : FindingStatus.values()) {
                        byStatus.put(status, 0L);
                }

                statusCounts.forEach(result -> byStatus.put(
                                result.getStatus(),
                                result.getTotal()));

                Map<FindingSeverity, Long> bySeverity = new EnumMap<>(FindingSeverity.class);

                for (FindingSeverity severity : FindingSeverity.values()) {
                        bySeverity.put(severity, 0L);
                }

                severityCounts.forEach(result -> bySeverity.put(
                                result.getSeverity(),
                                result.getTotal()));

                long total = 0L;

                for (Long count : byStatus.values()) {
                        if (count == null) {
                                throw new IllegalStateException(
                                                "El recuento de estados no puede ser nulo");
                        }

                        total += count;
                }

                return new FindingSummary(total, byStatus, bySeverity);
        }

        public FindingTrend getTrend(
                        Instant from,
                        Instant to,
                        FindingTrendInterval interval,
                        UUID assetId) {

                if (from == null || to == null || interval == null) {
                        throw new IllegalArgumentException(
                                        "from, to e interval son obligatorios");
                }

                if (!from.isBefore(to)) {
                        throw new IllegalArgumentException(
                                        "from debe ser anterior a to");
                }

                if (Duration.between(from, to).compareTo(MAX_TREND_RANGE) > 0) {
                        throw new IllegalArgumentException(
                                        "El rango de consulta no puede superar 366 días");
                }

                UUID organizationId = organizationContext.currentOrganizationId();

                List<FindingRepository.TrendCountProjection> aggregates = assetId == null
                                ? findingRepository.findTrendByOrganization(
                                                organizationId,
                                                from,
                                                to,
                                                interval.sqlValue())
                                : findingRepository.findTrendByOrganizationAndAssetId(
                                                organizationId,
                                                assetId,
                                                from,
                                                to,
                                                interval.sqlValue());

                Map<Instant, Map<FindingSeverity, Long>> buckets = new LinkedHashMap<>();

                Instant bucketStart = interval.bucketStart(from);

                while (bucketStart.isBefore(to)) {
                        Map<FindingSeverity, Long> counts = new EnumMap<>(FindingSeverity.class);

                        for (FindingSeverity severity : FindingSeverity.values()) {
                                counts.put(severity, 0L);
                        }

                        buckets.put(bucketStart, counts);
                        bucketStart = interval.nextBucket(bucketStart);
                }

                for (FindingRepository.TrendCountProjection aggregate : aggregates) {
                        LocalDate databaseBucketDate = Objects.requireNonNull(
                                        aggregate.getBucketDate(),
                                        "La consulta devolvió una fecha nula");

                        Instant resultBucketStart = databaseBucketDate
                                        .atStartOfDay(ZoneOffset.UTC)
                                        .toInstant();

                        Map<FindingSeverity, Long> counts = buckets.get(resultBucketStart);

                        if (counts == null) {
                                throw new IllegalStateException(
                                                "La consulta devolvió un periodo fuera del rango solicitado");
                        }

                        FindingSeverity severity = FindingSeverity.valueOf(
                                        Objects.requireNonNull(
                                                        aggregate.getSeverity(),
                                                        "La consulta devolvió una severidad nula"));

                        Long count = Objects.requireNonNull(
                                        aggregate.getTotal(),
                                        "La consulta devolvió un recuento nulo");

                        counts.put(severity, count);
                }

                List<FindingTrend.Point> points = new ArrayList<>();

                for (Map.Entry<Instant, Map<FindingSeverity, Long>> bucket : buckets.entrySet()) {

                        long total = 0L;

                        for (FindingSeverity severity : FindingSeverity.values()) {
                                Long severityCount = bucket.getValue().get(severity);

                                if (severityCount == null) {
                                        throw new IllegalStateException(
                                                        "El recuento por severidad no puede ser nulo");
                                }

                                total += severityCount;
                        }

                        points.add(new FindingTrend.Point(
                                        bucket.getKey(),
                                        total,
                                        bucket.getValue()));
                }

                return new FindingTrend(from, to, interval, points);
        }

        @Transactional
        public Finding create(
                        String title,
                        String description,
                        FindingSeverity severity) {

                return create(title, description, severity, null, null);
        }

        @Transactional
        public Finding create(
                        String title,
                        String description,
                        FindingSeverity severity,
                        UUID assetId) {

                return create(title, description, severity, assetId, null);
        }

        @Transactional
        public Finding create(
                        String title,
                        String description,
                        FindingSeverity severity,
                        UUID assetId,
                        Instant dueAt) {

                UUID organizationId = organizationContext.currentOrganizationId();
                ensureAssetCanBeLinked(assetId, organizationId);

                Finding finding = Finding.create(
                                title,
                                description,
                                severity,
                                assetId,
                                dueAt);

                Finding savedFinding = findingRepository
                                .save(new FindingEntity(finding, organizationId))
                                .toDomain();

                auditService.register(
                                savedFinding.id(),
                                AuditAction.CREATED,
                                currentActor());

                return savedFinding;
        }

        public Page<Finding> findPage(
                        int page,
                        int size,
                        FindingSeverity severity,
                        FindingStatus status) {

                return findPage(
                                page,
                                size,
                                null,
                                severity,
                                status);
        }

        public Page<Finding> findPage(
                        int page,
                        int size,
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status) {

                return findPage(
                                page,
                                size,
                                searchTerm,
                                severity,
                                status,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC);
        }

        public Page<Finding> findPage(
                        int page,
                        int size,
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        FindingSortField sortField,
                        FindingSortDirection sortDirection) {

                return findPage(
                                page,
                                size,
                                searchTerm,
                                severity,
                                status,
                                sortField,
                                sortDirection,
                                null,
                                null);
        }

        public Page<Finding> findPage(
                        int page,
                        int size,
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        FindingSortField sortField,
                        FindingSortDirection sortDirection,
                        Instant createdFrom,
                        Instant createdTo) {

                return findPage(
                                page,
                                size,
                                searchTerm,
                                severity,
                                status,
                                sortField,
                                sortDirection,
                                createdFrom,
                                createdTo,
                                null);
        }

        public Page<Finding> findPage(
                        int page,
                        int size,
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        FindingSortField sortField,
                        FindingSortDirection sortDirection,
                        Instant createdFrom,
                        Instant createdTo,
                        UUID assetId) {

                UUID organizationId = organizationContext.currentOrganizationId();

                Pageable pageable = createPageable(
                                page,
                                size,
                                sortField,
                                sortDirection);

                String normalizedSearchTerm = normalizeSearchTerm(searchTerm);

                Page<FindingEntity> entities = assetId == null
                                ? findingRepository.findPageByFilters(
                                                organizationId,
                                                normalizedSearchTerm,
                                                severity,
                                                status,
                                                createdFrom,
                                                createdTo,
                                                pageable)
                                : findingRepository.findPageByFiltersAndAssetId(
                                                organizationId,
                                                normalizedSearchTerm,
                                                severity,
                                                status,
                                                createdFrom,
                                                createdTo,
                                                assetId,
                                                pageable);

                return toDomainPage(entities);
        }

        public Page<Finding> findPage(
                        int page,
                        int size,
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        FindingSortField sortField,
                        FindingSortDirection sortDirection,
                        Instant createdFrom,
                        Instant createdTo,
                        UUID assetId,
                        Instant dueAtFrom,
                        Instant dueAtTo) {

                if (dueAtFrom == null && dueAtTo == null) {
                        return findPage(
                                        page,
                                        size,
                                        searchTerm,
                                        severity,
                                        status,
                                        sortField,
                                        sortDirection,
                                        createdFrom,
                                        createdTo,
                                        assetId);
                }

                if (createdFrom != null
                                && createdTo != null
                                && createdFrom.isAfter(createdTo)) {
                        throw new IllegalArgumentException(
                                        "createdFrom no puede ser posterior a createdTo");
                }
                if (dueAtFrom != null
                                && dueAtTo != null
                                && dueAtFrom.isAfter(dueAtTo)) {
                        throw new IllegalArgumentException(
                                        "dueAtFrom no puede ser posterior a dueAtTo");
                }

                UUID organizationId = organizationContext.currentOrganizationId();
                Pageable pageable = createPageable(page, size, sortField, sortDirection);
                Page<FindingEntity> entities = findingRepository.findPageByFiltersAndDueAtRange(
                                organizationId,
                                normalizeSearchTerm(searchTerm),
                                severity,
                                status,
                                createdFrom,
                                createdTo,
                                dueAtFrom,
                                dueAtTo,
                                assetId,
                                pageable);

                return toDomainPage(entities);
        }

        public List<Finding> findForExport(
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        Instant createdFrom,
                        Instant createdTo) {

                return findForExport(
                                searchTerm,
                                severity,
                                status,
                                createdFrom,
                                createdTo,
                                null);
        }

        public List<Finding> findForExport(
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        Instant createdFrom,
                        Instant createdTo,
                        UUID assetId) {

                return findForExport(
                                searchTerm,
                                severity,
                                status,
                                createdFrom,
                                createdTo,
                                assetId,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC);
        }

        public List<Finding> findForExport(
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        Instant createdFrom,
                        Instant createdTo,
                        UUID assetId,
                        Instant dueAtFrom,
                        Instant dueAtTo) {

                return findForExport(
                                searchTerm,
                                severity,
                                status,
                                createdFrom,
                                createdTo,
                                assetId,
                                dueAtFrom,
                                dueAtTo,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC);
        }

        public List<Finding> findForExport(
                        String searchTerm,
                        FindingSeverity severity,
                        FindingStatus status,
                        Instant createdFrom,
                        Instant createdTo,
                        UUID assetId,
                        Instant dueAtFrom,
                        Instant dueAtTo,
                        FindingSortField sortField,
                        FindingSortDirection sortDirection) {

                if (createdFrom != null
                                && createdTo != null
                                && createdFrom.isAfter(createdTo)) {
                        throw new IllegalArgumentException(
                                        "createdFrom no puede ser posterior a createdTo");
                }
                if (dueAtFrom != null
                                && dueAtTo != null
                                && dueAtFrom.isAfter(dueAtTo)) {
                        throw new IllegalArgumentException(
                                        "dueAtFrom no puede ser posterior a dueAtTo");
                }

                UUID organizationId = organizationContext.currentOrganizationId();
                Pageable pageable = createPageable(
                                0,
                                MAX_EXPORT_ROWS + 1,
                                sortField,
                                sortDirection);
                String normalizedSearchTerm = normalizeSearchTerm(searchTerm);

                Page<FindingEntity> entities;
                if (dueAtFrom != null || dueAtTo != null) {
                        entities = findingRepository.findPageByFiltersAndDueAtRange(
                                        organizationId,
                                        normalizedSearchTerm,
                                        severity,
                                        status,
                                        createdFrom,
                                        createdTo,
                                        dueAtFrom,
                                        dueAtTo,
                                        assetId,
                                        pageable);
                } else if (assetId == null) {
                        entities = findingRepository.findPageByFilters(
                                        organizationId,
                                        normalizedSearchTerm,
                                        severity,
                                        status,
                                        createdFrom,
                                        createdTo,
                                        pageable);
                } else {
                        entities = findingRepository.findPageByFiltersAndAssetId(
                                        organizationId,
                                        normalizedSearchTerm,
                                        severity,
                                        status,
                                        createdFrom,
                                        createdTo,
                                        assetId,
                                        pageable);
                }

                if (entities.getTotalElements() > MAX_EXPORT_ROWS) {
                        throw new FindingExportLimitExceededException(MAX_EXPORT_ROWS);
                }

                return toDomainPage(entities).getContent();
        }

        public Optional<Finding> findById(UUID id) {
                UUID organizationId = organizationContext.currentOrganizationId();

                return findingRepository
                                .findByIdAndOrganizationId(id, organizationId)
                                .map(entity -> Objects.requireNonNull(
                                                entity,
                                                "El repositorio devolvió una entidad nula")
                                                .toDomain());
        }

        public Finding getById(UUID id) {
                return findById(id)
                                .orElseThrow(() -> new FindingNotFoundException(id));
        }

        @Transactional
        public Finding updateStatus(
                        UUID id,
                        FindingStatus status) {
                return updateStatus(id, status, null);
        }

        @Transactional
        public Finding updateStatus(
                        UUID id,
                        FindingStatus status,
                        String reason) {

                UUID organizationId = organizationContext.currentOrganizationId();
                Finding currentFinding = getById(id);

                if (!currentFinding.status().canTransitionTo(status)) {
                        throw new FindingStatusTransitionException(
                                        id,
                                        currentFinding.status(),
                                        status);
                }

                Finding updatedFinding = currentFinding.withStatus(status);
                Finding savedFinding = save(updatedFinding, organizationId);

                String actor = currentActor();

                if (currentFinding.status() == status) {
                        auditService.register(
                                        savedFinding.id(),
                                        AuditAction.UPDATED,
                                        actor);
                } else if (reason == null) {
                        auditService.registerStatusChange(
                                        savedFinding.id(),
                                        currentFinding.status(),
                                        status,
                                        actor);
                } else {
                        auditService.registerStatusChange(
                                        savedFinding.id(),
                                        currentFinding.status(),
                                        status,
                                        actor,
                                        reason);
                }

                return savedFinding;
        }

        @Transactional
        public Finding update(
                        UUID id,
                        String title,
                        String description,
                        FindingSeverity severity) {

                UUID organizationId = organizationContext.currentOrganizationId();
                Finding currentFinding = getById(id);

                return updateFindingDetails(
                                currentFinding,
                                title,
                                description,
                                severity,
                                currentFinding.dueAt(),
                                organizationId);
        }

        @Transactional
        public Finding update(
                        UUID id,
                        String title,
                        String description,
                        FindingSeverity severity,
                        Instant dueAt) {

                UUID organizationId = organizationContext.currentOrganizationId();
                Finding currentFinding = getById(id);

                return updateFindingDetails(
                                currentFinding,
                                title,
                                description,
                                severity,
                                dueAt,
                                organizationId);
        }

        private Finding updateFindingDetails(
                        Finding currentFinding,
                        String title,
                        String description,
                        FindingSeverity severity,
                        Instant dueAt,
                        UUID organizationId) {

                Finding updatedFinding = currentFinding
                                .withDetails(title, description, severity)
                                .withDueAt(dueAt);

                Finding savedFinding = save(updatedFinding, organizationId);

                boolean severityChanged = currentFinding.severity() != severity;
                boolean dueDateChanged = !Objects.equals(currentFinding.dueAt(), dueAt);
                String actor = currentActor();

                if (severityChanged) {
                        auditService.registerSeverityChange(
                                        savedFinding.id(),
                                        currentFinding.severity(),
                                        severity,
                                        actor);
                }

                if (dueDateChanged) {
                        auditService.registerDueDateChange(
                                        savedFinding.id(),
                                        currentFinding.dueAt(),
                                        dueAt,
                                        actor);
                }

                if (!severityChanged && !dueDateChanged) {
                        auditService.register(
                                        savedFinding.id(),
                                        AuditAction.UPDATED,
                                        actor);
                }

                return savedFinding;
        }

        @Transactional
        public void deleteById(UUID id) {
                UUID organizationId = organizationContext.currentOrganizationId();

                if (!findingRepository.existsByIdAndOrganizationId(
                                id,
                                organizationId)) {
                        throw new FindingNotFoundException(id);
                }

                findingRepository.deleteByIdAndOrganizationId(
                                id,
                                organizationId);

                auditService.register(
                                id,
                                AuditAction.DELETED,
                                currentActor());
        }

        private Pageable createPageable(
                        int page,
                        int size,
                        FindingSortField sortField,
                        FindingSortDirection sortDirection) {

                FindingSortField effectiveSortField = sortField == null
                                ? FindingSortField.CREATED_AT
                                : sortField;

                FindingSortDirection effectiveSortDirection = sortDirection == null
                                ? FindingSortDirection.DESC
                                : sortDirection;

                Sort.Direction springDirection = effectiveSortDirection == FindingSortDirection.ASC
                                ? Sort.Direction.ASC
                                : Sort.Direction.DESC;

                Sort.Order primaryOrder = new Sort.Order(
                                springDirection,
                                effectiveSortField.parameter());
                if (effectiveSortField == FindingSortField.DUE_AT) {
                        primaryOrder = primaryOrder.nullsLast();
                }

                return PageRequest.of(
                                page,
                                size,
                                Sort.by(primaryOrder, Sort.Order.asc("id")));
        }

        private Page<Finding> toDomainPage(
                        Page<FindingEntity> entities) {

                return entities.map(entity -> Objects.requireNonNull(
                                entity,
                                "El repositorio devolvió una entidad nula")
                                .toDomain());
        }

        private String normalizeSearchTerm(String searchTerm) {
                if (searchTerm == null) {
                        return null;
                }

                String normalizedSearchTerm = searchTerm.trim();

                if (normalizedSearchTerm.isEmpty()) {
                        return null;
                }

                return normalizedSearchTerm
                                .replace("!", "!!")
                                .replace("%", "!%")
                                .replace("_", "!_");
        }

        private Finding save(
                        Finding finding,
                        UUID organizationId) {

                return findingRepository
                                .save(new FindingEntity(finding, organizationId))
                                .toDomain();
        }

        private String currentActor() {
                Authentication authentication = SecurityContextHolder
                                .getContext()
                                .getAuthentication();

                if (authentication == null || !authentication.isAuthenticated()) {
                        return SYSTEM_ACTOR;
                }

                if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
                        String preferredUsername = jwtAuthentication
                                        .getToken()
                                        .getClaimAsString("preferred_username");

                        if (preferredUsername != null && !preferredUsername.isBlank()) {
                                return preferredUsername;
                        }
                }

                String name = authentication.getName();

                return name == null || name.isBlank()
                                ? SYSTEM_ACTOR
                                : name;
        }

        private void ensureAssetCanBeLinked(
                        UUID assetId,
                        UUID organizationId) {

                if (assetId == null) {
                        return;
                }

                AssetEntity asset = assetRepository
                                .findByIdAndOrganizationId(assetId, organizationId)
                                .orElseThrow(() -> new AssetNotFoundException(assetId));

                if (asset.getStatus() == AssetStatus.ARCHIVED) {
                        throw new AssetArchivedException(assetId);
                }
        }

        @Transactional
        public Finding updateAsset(UUID id, UUID assetId) {
                UUID organizationId = organizationContext.currentOrganizationId();
                Finding currentFinding = getById(id);

                if (Objects.equals(currentFinding.assetId(), assetId)) {
                        return currentFinding;
                }

                ensureAssetCanBeLinked(assetId, organizationId);

                Finding updatedFinding = currentFinding.withAssetId(assetId);
                Finding savedFinding = save(updatedFinding, organizationId);

                auditService.registerAssetLinkChange(
                                savedFinding.id(),
                                currentFinding.assetId(),
                                savedFinding.assetId(),
                                currentActor());

                return savedFinding;
        }

        public Page<Finding> findOverduePage(int page, int size) {
                UUID organizationId = organizationContext.currentOrganizationId();

                Pageable pageable = PageRequest.of(
                                page,
                                size,
                                Sort.by(
                                                Sort.Order.asc("dueAt"),
                                                Sort.Order.asc("id")));

                Page<FindingEntity> entities = findingRepository
                                .findByOrganizationIdAndDueAtLessThanEqualAndStatusIn(
                                                organizationId,
                                                Instant.now(),
                                                List.of(
                                                                FindingStatus.OPEN,
                                                                FindingStatus.IN_PROGRESS),
                                                pageable);

                return toDomainPage(entities);
        }

        public Page<Finding> findOverduePage(
                        int page,
                        int size,
                        FindingSeverity severity,
                        UUID assetId) {
                if (severity == null && assetId == null) {
                        return findOverduePage(page, size);
                }

                UUID organizationId = organizationContext.currentOrganizationId();
                Pageable pageable = PageRequest.of(
                                page,
                                size,
                                Sort.by(
                                                Sort.Order.asc("dueAt"),
                                                Sort.Order.asc("id")));

                Page<FindingEntity> entities = findingRepository
                                .findPageOverdueByOrganizationAndFilters(
                                                organizationId,
                                                Instant.now(),
                                                List.of(
                                                                FindingStatus.OPEN,
                                                                FindingStatus.IN_PROGRESS),
                                                severity,
                                                assetId,
                                                pageable);

                return toDomainPage(entities);
        }

        public FindingOverdueSummary getOverdueSummary() {
                UUID organizationId = organizationContext.currentOrganizationId();
                Instant asOf = Instant.now();

                List<FindingRepository.OverdueCountProjection> counts = findingRepository
                                .countOverdueByOrganizationAndStatuses(
                                                organizationId,
                                                asOf,
                                                List.of(
                                                                FindingStatus.OPEN,
                                                                FindingStatus.IN_PROGRESS));

                Map<FindingStatus, Long> byStatus = new EnumMap<>(FindingStatus.class);

                for (FindingStatus status : FindingStatus.values()) {
                        byStatus.put(status, 0L);
                }

                Map<FindingSeverity, Long> bySeverity = new EnumMap<>(FindingSeverity.class);

                for (FindingSeverity severity : FindingSeverity.values()) {
                        bySeverity.put(severity, 0L);
                }

                for (FindingRepository.OverdueCountProjection count : counts) {
                        FindingStatus status = Objects.requireNonNull(
                                        count.getStatus(),
                                        "El estado del recuento no puede ser nulo");

                        FindingSeverity severity = Objects.requireNonNull(
                                        count.getSeverity(),
                                        "La severidad del recuento no puede ser nula");

                        Long value = Objects.requireNonNull(
                                        count.getTotal(),
                                        "El recuento no puede ser nulo");

                        byStatus.put(status, byStatus.get(status) + value);
                        bySeverity.put(severity, bySeverity.get(severity) + value);
                }

                long total = 0L;

                for (Long count : byStatus.values()) {
                        if (count == null) {
                                throw new IllegalStateException(
                                                "El recuento de estados no puede ser nulo");
                        }

                        total += count;
                }

                return new FindingOverdueSummary(
                                asOf,
                                total,
                                byStatus,
                                bySeverity);
        }

        @Transactional
        public List<Finding> updateStatuses(
                        List<UUID> findingIds,
                        FindingStatus targetStatus) {
                return updateStatuses(findingIds, targetStatus, null);
        }

        @Transactional
        public List<Finding> updateStatuses(
                        List<UUID> findingIds,
                        FindingStatus targetStatus,
                        String reason) {

                if (findingIds == null || findingIds.isEmpty()) {
                        throw new IllegalArgumentException(
                                        "Debe indicarse al menos un hallazgo");
                }

                if (findingIds.size() > MAX_BULK_STATUS_ITEMS) {
                        throw new IllegalArgumentException(
                                        "No se pueden actualizar más de 100 hallazgos en una operación");
                }

                if (findingIds.stream().anyMatch(Objects::isNull)) {
                        throw new IllegalArgumentException(
                                        "Los identificadores de hallazgos no pueden ser nulos");
                }

                if (targetStatus == null) {
                        throw new IllegalArgumentException(
                                        "El estado de destino es obligatorio");
                }

                LinkedHashSet<UUID> uniqueIds = new LinkedHashSet<>(findingIds);

                if (uniqueIds.size() != findingIds.size()) {
                        throw new IllegalArgumentException(
                                        "La lista contiene identificadores duplicados");
                }

                List<UUID> orderedIds = List.copyOf(uniqueIds);
                UUID organizationId = organizationContext.currentOrganizationId();

                List<FindingEntity> entities = findingRepository.findAllByIdsAndOrganizationId(
                                orderedIds,
                                organizationId);

                Map<UUID, Finding> currentFindings = new LinkedHashMap<>();

                for (FindingEntity entity : entities) {
                        Finding finding = Objects.requireNonNull(
                                        entity,
                                        "El repositorio devolvió una entidad nula")
                                        .toDomain();

                        currentFindings.put(finding.id(), finding);
                }

                // Validar todo el lote antes de escribir o generar auditoría.
                for (UUID id : orderedIds) {
                        Finding currentFinding = currentFindings.get(id);

                        if (currentFinding == null) {
                                throw new FindingNotFoundException(id);
                        }

                        if (!currentFinding.status().canTransitionTo(targetStatus)) {
                                throw new FindingStatusTransitionException(
                                                id,
                                                currentFinding.status(),
                                                targetStatus);
                        }
                }

                String actor = currentActor();
                List<Finding> updatedFindings = new ArrayList<>();

                for (UUID id : orderedIds) {
                        Finding currentFinding = currentFindings.get(id);
                        Finding updatedFinding = currentFinding.withStatus(targetStatus);
                        Finding savedFinding = save(updatedFinding, organizationId);

                        if (currentFinding.status() == targetStatus) {
                                auditService.register(
                                                savedFinding.id(),
                                                AuditAction.UPDATED,
                                                actor);
                        } else if (reason == null) {
                                auditService.registerStatusChange(
                                                savedFinding.id(),
                                                currentFinding.status(),
                                                targetStatus,
                                                actor);
                        } else {
                                auditService.registerStatusChange(
                                                savedFinding.id(),
                                                currentFinding.status(),
                                                targetStatus,
                                                actor,
                                                reason);
                        }

                        updatedFindings.add(savedFinding);
                }

                return List.copyOf(updatedFindings);
        }
}
