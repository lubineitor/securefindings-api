package com.securefindings.asset.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.asset.api.AssetRiskRankingItemResponse;
import com.securefindings.asset.api.AssetRiskRankingResponse;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.finding.persistence.FindingRepository.AssetRiskRankingProjection;
import com.securefindings.security.OrganizationContext;

@Service
@Transactional(readOnly = true)
public class AssetRiskRankingService {

        public static final int MAX_PAGE_SIZE = 100;
        public static final int MAX_EXPORT_ROWS = 1000;

        private static final List<FindingStatus> OPEN_STATUSES = List.of(
                        FindingStatus.OPEN,
                        FindingStatus.IN_PROGRESS);

        private final FindingRepository findingRepository;
        private final OrganizationContext organizationContext;

        public AssetRiskRankingService(
                        FindingRepository findingRepository,
                        OrganizationContext organizationContext) {
                this.findingRepository = Objects.requireNonNull(findingRepository);
                this.organizationContext = Objects.requireNonNull(organizationContext);
        }

        public AssetRiskRankingResponse findPage(
                        int page,
                        int size,
                        AssetEnvironment environment,
                        AssetCriticality criticality) {

                validatePage(page, size);

                UUID organizationId = organizationContext.currentOrganizationId();
                Page<AssetRiskRankingProjection> rankingPage = findRankingPage(
                                organizationId,
                                environment,
                                criticality,
                                page,
                                size);

                long firstPosition = (long) rankingPage.getNumber() * rankingPage.getSize() + 1L;
                List<AssetRiskRankingItemResponse> content = toItems(
                                rankingPage.getContent(),
                                firstPosition);

                return new AssetRiskRankingResponse(
                                content,
                                rankingPage.getNumber(),
                                rankingPage.getSize(),
                                rankingPage.getTotalElements(),
                                rankingPage.getTotalPages(),
                                rankingPage.isFirst(),
                                rankingPage.isLast());
        }

        public List<AssetRiskRankingItemResponse> findForExport(
                        AssetEnvironment environment,
                        AssetCriticality criticality) {

                UUID organizationId = organizationContext.currentOrganizationId();

                Page<AssetRiskRankingProjection> rankingPage = findRankingPage(
                                organizationId,
                                environment,
                                criticality,
                                0,
                                MAX_EXPORT_ROWS + 1);

                if (rankingPage.getTotalElements() > MAX_EXPORT_ROWS
                                || rankingPage.getContent().size() > MAX_EXPORT_ROWS) {
                        throw new AssetExportLimitExceededException(MAX_EXPORT_ROWS);
                }

                return toItems(rankingPage.getContent(), 1L);
        }

        private Page<AssetRiskRankingProjection> findRankingPage(
                        UUID organizationId,
                        AssetEnvironment environment,
                        AssetCriticality criticality,
                        int page,
                        int size) {

                return Objects.requireNonNull(
                                findingRepository.findAssetRiskRankingByOrganizationId(
                                                organizationId,
                                                AssetStatus.ACTIVE,
                                                environment,
                                                criticality,
                                                OPEN_STATUSES,
                                                FindingSeverity.CRITICAL,
                                                FindingSeverity.HIGH,
                                                FindingSeverity.MEDIUM,
                                                FindingSeverity.LOW,
                                                PageRequest.of(page, size)),
                                "El repositorio devolvió una página nula");
        }

        private List<AssetRiskRankingItemResponse> toItems(
                        List<AssetRiskRankingProjection> projections,
                        long firstPosition) {

                List<AssetRiskRankingItemResponse> items = new ArrayList<>(projections.size());

                for (int index = 0; index < projections.size(); index++) {
                        AssetRiskRankingProjection projection = Objects.requireNonNull(
                                        projections.get(index),
                                        "El repositorio devolvió una fila nula");

                        items.add(new AssetRiskRankingItemResponse(
                                        firstPosition + index,
                                        projection.getAssetId(),
                                        projection.getAssetName(),
                                        projection.getAssetIdentifier(),
                                        projection.getCriticality(),
                                        requireCount(projection.getOpenFindingCount()),
                                        requireCount(projection.getCriticalFindingCount()),
                                        requireCount(projection.getHighFindingCount()),
                                        requireCount(projection.getMediumFindingCount()),
                                        requireCount(projection.getLowFindingCount())));
                }

                return items;
        }

        private void validatePage(int page, int size) {
                if (page < 0) {
                        throw new IllegalArgumentException("page no puede ser negativo");
                }

                if (size < 1 || size > MAX_PAGE_SIZE) {
                        throw new IllegalArgumentException(
                                        "size debe estar entre 1 y " + MAX_PAGE_SIZE);
                }
        }

        private long requireCount(Long count) {
                if (count == null || count < 0L) {
                        throw new IllegalStateException(
                                        "El repositorio devolvió un recuento inválido");
                }

                return count;
        }
}