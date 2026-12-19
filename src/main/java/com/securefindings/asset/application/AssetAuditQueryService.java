package com.securefindings.asset.application;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.domain.AssetAuditAction;
import com.securefindings.asset.persistence.AssetAuditEntity;
import com.securefindings.asset.persistence.AssetAuditRepository;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class AssetAuditQueryService {

        public static final int MAX_EXPORT_ROWS = 1000;

        private final AssetAuditRepository assetAuditRepository;
        private final OrganizationContext organizationContext;

        public AssetAuditQueryService(
                        AssetAuditRepository assetAuditRepository,
                        OrganizationContext organizationContext) {
                this.assetAuditRepository = Objects.requireNonNull(assetAuditRepository);
                this.organizationContext = Objects.requireNonNull(organizationContext);
        }

        public Page<AssetAuditEntity> findPageByAssetId(
                        UUID assetId,
                        int page,
                        int size,
                        AssetAuditAction action,
                        String requestId,
                        String actor,
                        Instant occurredFrom,
                        Instant occurredTo) {

                validateDateRange(occurredFrom, occurredTo);

                UUID organizationId = organizationContext.currentOrganizationId();

                return assetAuditRepository.findPageByAssetIdAndOrganizationIdAndFilters(
                                assetId,
                                organizationId,
                                action,
                                requestId,
                                actor,
                                occurredFrom,
                                occurredTo,
                                createPageable(page, size));
        }

        public Page<AssetAuditEntity> findPageByOrganization(
                        int page,
                        int size,
                        AssetAuditAction action,
                        String requestId,
                        String actor,
                        Instant occurredFrom,
                        Instant occurredTo) {

                validateDateRange(occurredFrom, occurredTo);

                UUID organizationId = organizationContext.currentOrganizationId();

                return assetAuditRepository.findPageByOrganizationIdAndFilters(
                                organizationId,
                                action,
                                requestId,
                                actor,
                                occurredFrom,
                                occurredTo,
                                createPageable(page, size));
        }

        public List<AssetAuditEntity> findForOrganizationExport(
                        AssetAuditAction action,
                        String requestId,
                        String actor,
                        Instant occurredFrom,
                        Instant occurredTo) {

                validateDateRange(occurredFrom, occurredTo);

                UUID organizationId = organizationContext.currentOrganizationId();

                Page<AssetAuditEntity> auditPage = assetAuditRepository.findPageByOrganizationIdAndFilters(
                                organizationId,
                                action,
                                requestId,
                                actor,
                                occurredFrom,
                                occurredTo,
                                createExportPageable());

                validateExportLimit(auditPage);

                return auditPage.getContent();
        }

        public List<AssetAuditEntity> findForAssetExport(
                        UUID assetId,
                        AssetAuditAction action,
                        String requestId,
                        String actor,
                        Instant occurredFrom,
                        Instant occurredTo) {

                validateDateRange(occurredFrom, occurredTo);

                UUID organizationId = organizationContext.currentOrganizationId();

                Page<AssetAuditEntity> auditPage = assetAuditRepository.findPageByAssetIdAndOrganizationIdAndFilters(
                                assetId,
                                organizationId,
                                action,
                                requestId,
                                actor,
                                occurredFrom,
                                occurredTo,
                                createExportPageable());

                validateExportLimit(auditPage);

                return auditPage.getContent();
        }

        private Pageable createExportPageable() {
                return PageRequest.of(
                                0,
                                MAX_EXPORT_ROWS + 1,
                                Sort.by(
                                                Sort.Order.asc("occurredAt"),
                                                Sort.Order.asc("id")));
        }

        private void validateExportLimit(Page<AssetAuditEntity> auditPage) {
                if (auditPage.getTotalElements() > MAX_EXPORT_ROWS
                                || auditPage.getContent().size() > MAX_EXPORT_ROWS) {
                        throw new AssetAuditExportLimitExceededException(MAX_EXPORT_ROWS);
                }
        }

        private Pageable createPageable(int page, int size) {
                return PageRequest.of(
                                page,
                                size,
                                Sort.by(
                                                Sort.Order.asc("occurredAt"),
                                                Sort.Order.asc("id")));
        }

        private void validateDateRange(Instant occurredFrom, Instant occurredTo) {
                if (occurredFrom != null
                                && occurredTo != null
                                && occurredFrom.isAfter(occurredTo)) {
                        throw new IllegalArgumentException(
                                        "occurredFrom debe ser anterior o igual a occurredTo");
                }
        }
}
