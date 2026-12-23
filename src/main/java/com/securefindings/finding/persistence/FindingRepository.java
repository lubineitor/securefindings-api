package com.securefindings.finding.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;

public interface FindingRepository
        extends JpaRepository<FindingEntity, UUID> {

    interface OverdueCountProjection {
        FindingStatus getStatus();

        FindingSeverity getSeverity();

        Long getTotal();
    }

    interface DueSoonCountProjection {
        FindingStatus getStatus();

        FindingSeverity getSeverity();

        Long getTotal();
    }

    interface TrendCountProjection {
        LocalDate getBucketDate();

        String getSeverity();

        Long getTotal();
    }

    interface AssetRiskRankingProjection {
        UUID getAssetId();

        String getAssetName();

        String getAssetIdentifier();

        AssetCriticality getCriticality();

        Long getOpenFindingCount();

        Long getCriticalFindingCount();

        Long getHighFindingCount();

        Long getMediumFindingCount();

        Long getLowFindingCount();
    }

    Optional<FindingEntity> findByIdAndOrganizationId(
            UUID id,
            UUID organizationId);

    boolean existsByIdAndOrganizationId(
            UUID id,
            UUID organizationId);

    void deleteByIdAndOrganizationId(
            UUID id,
            UUID organizationId);

    boolean existsByOrganizationIdAndAssetId(UUID organizationId, UUID assetId);

    @Query("""
            SELECT finding
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND (
                    COALESCE(:searchTerm, '') = ''
                    OR LOWER(finding.title) LIKE LOWER(
                            CONCAT('%', COALESCE(:searchTerm, ''), '%')) ESCAPE '!'
                    OR LOWER(finding.description) LIKE LOWER(
                            CONCAT('%', COALESCE(:searchTerm, ''), '%')) ESCAPE '!'
              )
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:status IS NULL OR finding.status = :status)
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
              AND finding.dueAt >= COALESCE(:dueAtFrom, finding.dueAt)
              AND finding.dueAt <= COALESCE(:dueAtTo, finding.dueAt)
              AND (:assetId IS NULL OR finding.assetId = :assetId)
            """)
    Page<FindingEntity> findPageByFiltersAndDueAtRange(
            @Param("organizationId") UUID organizationId,
            @Param("searchTerm") String searchTerm,
            @Param("severity") FindingSeverity severity,
            @Param("status") FindingStatus status,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo,
            @Param("dueAtFrom") Instant dueAtFrom,
            @Param("dueAtTo") Instant dueAtTo,
            @Param("assetId") UUID assetId,
            Pageable pageable);

    @Query("""
            SELECT finding
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND (
                    COALESCE(:searchTerm, '') = ''
                    OR LOWER(finding.title) LIKE LOWER(
                            CONCAT('%', COALESCE(:searchTerm, ''), '%')) ESCAPE '!'
                    OR LOWER(finding.description) LIKE LOWER(
                            CONCAT('%', COALESCE(:searchTerm, ''), '%')) ESCAPE '!'
              )
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:status IS NULL OR finding.status = :status)
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
            """)
    Page<FindingEntity> findPageByFilters(
            @Param("organizationId") UUID organizationId,
            @Param("searchTerm") String searchTerm,
            @Param("severity") FindingSeverity severity,
            @Param("status") FindingStatus status,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo,
            Pageable pageable);

    interface StatusCountProjection {
        FindingStatus getStatus();

        Long getTotal();
    }

    interface SeverityCountProjection {
        FindingSeverity getSeverity();

        Long getTotal();
    }

    @Query("""
            SELECT finding.status AS status, COUNT(finding.id) AS total
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
            GROUP BY finding.status
            """)
    List<StatusCountProjection> countStatusesByOrganization(
            @Param("organizationId") UUID organizationId,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo);

    @Query("""
            SELECT finding.severity AS severity, COUNT(finding.id) AS total
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
            GROUP BY finding.severity
            """)
    List<SeverityCountProjection> countSeveritiesByOrganization(
            @Param("organizationId") UUID organizationId,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo);

    @Query(value = """
            SELECT asset.id AS assetId,
                   asset.name AS assetName,
                   asset.identifier AS assetIdentifier,
                   asset.criticality AS criticality,
                   COUNT(finding.id) AS openFindingCount,
                   SUM(CASE WHEN finding.severity = :criticalSeverity
                       THEN 1 ELSE 0 END) AS criticalFindingCount,
                   SUM(CASE WHEN finding.severity = :highSeverity
                       THEN 1 ELSE 0 END) AS highFindingCount,
                   SUM(CASE WHEN finding.severity = :mediumSeverity
                       THEN 1 ELSE 0 END) AS mediumFindingCount,
                   SUM(CASE WHEN finding.severity = :lowSeverity
                       THEN 1 ELSE 0 END) AS lowFindingCount
            FROM AssetEntity asset, FindingEntity finding
            WHERE asset.organizationId = :organizationId
              AND finding.organizationId = :organizationId
              AND finding.assetId = asset.id
              AND asset.status = :assetStatus
              AND (:environment IS NULL
                   OR asset.environment = :environment)
              AND (:criticality IS NULL
                   OR asset.criticality = :criticality)
              AND finding.status IN :openStatuses
            GROUP BY asset.id,
                     asset.name,
                     asset.identifier,
                     asset.criticality
            ORDER BY
                   SUM(CASE WHEN finding.severity = :criticalSeverity
                       THEN 1 ELSE 0 END) DESC,
                   SUM(CASE WHEN finding.severity = :highSeverity
                       THEN 1 ELSE 0 END) DESC,
                   SUM(CASE WHEN finding.severity = :mediumSeverity
                       THEN 1 ELSE 0 END) DESC,
                   SUM(CASE WHEN finding.severity = :lowSeverity
                       THEN 1 ELSE 0 END) DESC,
                   asset.name ASC,
                   asset.id ASC
            """, countQuery = """
            SELECT COUNT(DISTINCT asset.id)
            FROM AssetEntity asset, FindingEntity finding
            WHERE asset.organizationId = :organizationId
              AND finding.organizationId = :organizationId
              AND finding.assetId = asset.id
              AND asset.status = :assetStatus
              AND (:environment IS NULL
                   OR asset.environment = :environment)
              AND (:criticality IS NULL
                   OR asset.criticality = :criticality)
              AND finding.status IN :openStatuses
            """)
    Page<AssetRiskRankingProjection> findAssetRiskRankingByOrganizationId(
            @Param("organizationId") UUID organizationId,
            @Param("assetStatus") AssetStatus assetStatus,
            @Param("environment") AssetEnvironment environment,
            @Param("criticality") AssetCriticality criticality,
            @Param("openStatuses") List<FindingStatus> openStatuses,
            @Param("criticalSeverity") FindingSeverity criticalSeverity,
            @Param("highSeverity") FindingSeverity highSeverity,
            @Param("mediumSeverity") FindingSeverity mediumSeverity,
            @Param("lowSeverity") FindingSeverity lowSeverity,
            Pageable pageable);

    boolean existsByOrganizationId(UUID organizationId);

    @Query("""
            SELECT finding
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.assetId = :assetId
              AND (
                    COALESCE(:searchTerm, '') = ''
                    OR LOWER(finding.title) LIKE LOWER(
                            CONCAT('%', COALESCE(:searchTerm, ''), '%')) ESCAPE '!'
                    OR LOWER(finding.description) LIKE LOWER(
                            CONCAT('%', COALESCE(:searchTerm, ''), '%')) ESCAPE '!'
              )
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:status IS NULL OR finding.status = :status)
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
            """)
    Page<FindingEntity> findPageByFiltersAndAssetId(
            @Param("organizationId") UUID organizationId,
            @Param("searchTerm") String searchTerm,
            @Param("severity") FindingSeverity severity,
            @Param("status") FindingStatus status,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo,
            @Param("assetId") UUID assetId,
            Pageable pageable);

    @Query("""
            SELECT finding.status AS status, COUNT(finding.id) AS total
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.assetId = :assetId
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
            GROUP BY finding.status
            """)
    List<StatusCountProjection> countStatusesByOrganizationAndAssetId(
            @Param("organizationId") UUID organizationId,
            @Param("assetId") UUID assetId,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo);

    @Query("""
            SELECT finding.severity AS severity, COUNT(finding.id) AS total
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.assetId = :assetId
              AND finding.createdAt >= COALESCE(:createdFrom, finding.createdAt)
              AND finding.createdAt <= COALESCE(:createdTo, finding.createdAt)
            GROUP BY finding.severity
            """)
    List<SeverityCountProjection> countSeveritiesByOrganizationAndAssetId(
            @Param("organizationId") UUID organizationId,
            @Param("assetId") UUID assetId,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo);

    Page<FindingEntity> findByOrganizationIdAndDueAtLessThanEqualAndStatusIn(
            UUID organizationId,
            Instant dueAt,
            List<FindingStatus> statuses,
            Pageable pageable);

    @Query(value = """
            SELECT finding
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.dueAt <= :asOf
              AND finding.status IN :statuses
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:assetId IS NULL OR finding.assetId = :assetId)
            """, countQuery = """
            SELECT COUNT(finding.id)
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.dueAt <= :asOf
              AND finding.status IN :statuses
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:assetId IS NULL OR finding.assetId = :assetId)
            """)
    Page<FindingEntity> findPageOverdueByOrganizationAndFilters(
            @Param("organizationId") UUID organizationId,
            @Param("asOf") Instant asOf,
            @Param("statuses") List<FindingStatus> statuses,
            @Param("severity") FindingSeverity severity,
            @Param("assetId") UUID assetId,
            Pageable pageable);

    @Query("""
            SELECT finding.status AS status,
                   finding.severity AS severity,
                   COUNT(finding.id) AS total
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.dueAt <= :asOf
              AND finding.status IN :statuses
            GROUP BY finding.status, finding.severity
            """)
    List<OverdueCountProjection> countOverdueByOrganizationAndStatuses(
            @Param("organizationId") UUID organizationId,
            @Param("asOf") Instant asOf,
            @Param("statuses") List<FindingStatus> statuses);

    @Query(value = """
            SELECT date_trunc(:interval, finding.created_at AT TIME ZONE 'UTC')::date AS "bucketDate",
                   finding.severity AS severity,
                   COUNT(finding.id) AS total
            FROM findings finding
            WHERE finding.organization_id = :organizationId
              AND finding.created_at >= :fromInclusive
              AND finding.created_at < :toExclusive
            GROUP BY 1, finding.severity
            ORDER BY 1
            """, nativeQuery = true)
    List<TrendCountProjection> findTrendByOrganization(
            @Param("organizationId") UUID organizationId,
            @Param("fromInclusive") Instant fromInclusive,
            @Param("toExclusive") Instant toExclusive,
            @Param("interval") String interval);

    @Query(value = """
            SELECT date_trunc(:interval, finding.created_at AT TIME ZONE 'UTC')::date AS "bucketDate",
                   finding.severity AS severity,
                   COUNT(finding.id) AS total
            FROM findings finding
            WHERE finding.organization_id = :organizationId
              AND finding.asset_id = :assetId
              AND finding.created_at >= :fromInclusive
              AND finding.created_at < :toExclusive
            GROUP BY 1, finding.severity
            ORDER BY 1
            """, nativeQuery = true)
    List<TrendCountProjection> findTrendByOrganizationAndAssetId(
            @Param("organizationId") UUID organizationId,
            @Param("assetId") UUID assetId,
            @Param("fromInclusive") Instant fromInclusive,
            @Param("toExclusive") Instant toExclusive,
            @Param("interval") String interval);

    @Query("""
            SELECT finding
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.id IN :ids
            """)
    List<FindingEntity> findAllByIdsAndOrganizationId(
            @Param("ids") List<UUID> ids,
            @Param("organizationId") UUID organizationId);

    Page<FindingEntity> findByOrganizationIdAndDueAtGreaterThanAndDueAtLessThanEqualAndStatusIn(
            UUID organizationId,
            Instant dueAtAfter,
            Instant dueAtAtMost,
            List<FindingStatus> statuses,
            Pageable pageable);

    @Query("""
            SELECT finding.status AS status,
                   finding.severity AS severity,
                   COUNT(finding.id) AS total
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.dueAt > :asOf
              AND finding.dueAt <= :dueAtUntil
              AND finding.status IN :statuses
            GROUP BY finding.status, finding.severity
            """)
    List<DueSoonCountProjection> countDueSoonByOrganizationAndStatuses(
            @Param("organizationId") UUID organizationId,
            @Param("asOf") Instant asOf,
            @Param("dueAtUntil") Instant dueAtUntil,
            @Param("statuses") List<FindingStatus> statuses);

    @Query(value = """
            SELECT finding
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.dueAt > :asOf
              AND finding.dueAt <= :dueAtUntil
              AND finding.status IN :statuses
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:assetId IS NULL OR finding.assetId = :assetId)
            """, countQuery = """
            SELECT COUNT(finding.id)
            FROM FindingEntity finding
            WHERE finding.organizationId = :organizationId
              AND finding.dueAt > :asOf
              AND finding.dueAt <= :dueAtUntil
              AND finding.status IN :statuses
              AND (:severity IS NULL OR finding.severity = :severity)
              AND (:assetId IS NULL OR finding.assetId = :assetId)
            """)
    Page<FindingEntity> findPageDueSoonByOrganizationAndFilters(
            @Param("organizationId") UUID organizationId,
            @Param("asOf") Instant asOf,
            @Param("dueAtUntil") Instant dueAtUntil,
            @Param("statuses") List<FindingStatus> statuses,
            @Param("severity") FindingSeverity severity,
            @Param("assetId") UUID assetId,
            Pageable pageable);
}
