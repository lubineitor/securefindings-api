package com.securefindings.asset.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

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

@ExtendWith(MockitoExtension.class)
class AssetRiskRankingServiceTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "11111111-1111-1111-1111-111111111111");

        private static final UUID ASSET_ID = UUID.fromString(
                        "22222222-2222-2222-2222-222222222222");

        @Mock
        private FindingRepository findingRepository;

        @Mock
        private OrganizationContext organizationContext;

        private AssetRiskRankingService rankingService;

        @BeforeEach
        void setUp() {
                rankingService = new AssetRiskRankingService(
                                findingRepository,
                                organizationContext);
        }

        @Test
        void deberiaConstruirElRankingPaginadoParaLaOrganizacionActual() {
                AssetRiskRankingProjection projection = sampleProjection();

                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);

                when(findingRepository.findAssetRiskRankingByOrganizationId(
                                eq(ORGANIZATION_ID),
                                eq(AssetStatus.ACTIVE),
                                eq(AssetEnvironment.PRODUCTION),
                                eq(AssetCriticality.CRITICAL),
                                eq(List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS)),
                                eq(FindingSeverity.CRITICAL),
                                eq(FindingSeverity.HIGH),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.LOW),
                                any(Pageable.class)))
                                .thenAnswer(invocation -> {
                                        Pageable pageable = invocation.getArgument(9);
                                        return new PageImpl<>(
                                                        List.of(projection),
                                                        pageable,
                                                        21L);
                                });

                AssetRiskRankingResponse response = rankingService.findPage(
                                2,
                                10,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.CRITICAL);

                assertEquals(2, response.page());
                assertEquals(10, response.size());
                assertEquals(21L, response.totalElements());
                assertEquals(3, response.totalPages());
                assertEquals(21L, response.content().get(0).position());
                assertEquals(ASSET_ID, response.content().get(0).assetId());
                assertEquals("API de pagos", response.content().get(0).assetName());
                assertEquals(4L, response.content().get(0).openFindingCount());
                assertEquals(2L, response.content().get(0).criticalFindingCount());
                assertEquals(1L, response.content().get(0).highFindingCount());
                assertEquals(1L, response.content().get(0).mediumFindingCount());
                assertEquals(0L, response.content().get(0).lowFindingCount());

                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

                verify(findingRepository).findAssetRiskRankingByOrganizationId(
                                eq(ORGANIZATION_ID),
                                eq(AssetStatus.ACTIVE),
                                eq(AssetEnvironment.PRODUCTION),
                                eq(AssetCriticality.CRITICAL),
                                eq(List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS)),
                                eq(FindingSeverity.CRITICAL),
                                eq(FindingSeverity.HIGH),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.LOW),
                                pageableCaptor.capture());

                assertEquals(2, pageableCaptor.getValue().getPageNumber());
                assertEquals(10, pageableCaptor.getValue().getPageSize());
        }

        @Test
        void deberiaExportarElRankingFiltradoDeLaOrganizacionActual() {
                AssetRiskRankingProjection projection = sampleProjection();

                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);

                stubExportPage(projection, 1L);

                List<AssetRiskRankingItemResponse> items = rankingService.findForExport(
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.CRITICAL);

                assertEquals(1, items.size());
                assertEquals(1L, items.get(0).position());
                assertEquals(ASSET_ID, items.get(0).assetId());
                assertEquals(4L, items.get(0).openFindingCount());

                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

                verify(findingRepository).findAssetRiskRankingByOrganizationId(
                                eq(ORGANIZATION_ID),
                                eq(AssetStatus.ACTIVE),
                                eq(AssetEnvironment.PRODUCTION),
                                eq(AssetCriticality.CRITICAL),
                                eq(List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS)),
                                eq(FindingSeverity.CRITICAL),
                                eq(FindingSeverity.HIGH),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.LOW),
                                pageableCaptor.capture());

                assertEquals(0, pageableCaptor.getValue().getPageNumber());
                assertEquals(
                                AssetRiskRankingService.MAX_EXPORT_ROWS + 1,
                                pageableCaptor.getValue().getPageSize());
        }

        @Test
        void deberiaRechazarLaExportacionQueSuperaElLimite() {
                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);

                stubExportPage(sampleProjection(),
                                AssetRiskRankingService.MAX_EXPORT_ROWS + 1L);

                AssetExportLimitExceededException exception = assertThrows(
                                AssetExportLimitExceededException.class,
                                () -> rankingService.findForExport(
                                                AssetEnvironment.PRODUCTION,
                                                AssetCriticality.CRITICAL));

                assertEquals(
                                AssetRiskRankingService.MAX_EXPORT_ROWS,
                                exception.maximumRows());
        }

        private void stubExportPage(
                        AssetRiskRankingProjection projection,
                        long totalElements) {

                when(findingRepository.findAssetRiskRankingByOrganizationId(
                                eq(ORGANIZATION_ID),
                                eq(AssetStatus.ACTIVE),
                                eq(AssetEnvironment.PRODUCTION),
                                eq(AssetCriticality.CRITICAL),
                                eq(List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS)),
                                eq(FindingSeverity.CRITICAL),
                                eq(FindingSeverity.HIGH),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.LOW),
                                any(Pageable.class)))
                                .thenAnswer(invocation -> {
                                        Pageable pageable = invocation.getArgument(9);
                                        return new PageImpl<>(
                                                        List.of(projection),
                                                        pageable,
                                                        totalElements);
                                });
        }

        private AssetRiskRankingProjection sampleProjection() {
                return new RankingProjection(
                                ASSET_ID,
                                "API de pagos",
                                "https://payments.example.test",
                                AssetCriticality.CRITICAL,
                                4L,
                                2L,
                                1L,
                                1L,
                                0L);
        }

        private record RankingProjection(
                        UUID assetId,
                        String assetName,
                        String assetIdentifier,
                        AssetCriticality criticality,
                        Long openFindingCount,
                        Long criticalFindingCount,
                        Long highFindingCount,
                        Long mediumFindingCount,
                        Long lowFindingCount)
                        implements AssetRiskRankingProjection {

                @Override
                public UUID getAssetId() {
                        return assetId;
                }

                @Override
                public String getAssetName() {
                        return assetName;
                }

                @Override
                public String getAssetIdentifier() {
                        return assetIdentifier;
                }

                @Override
                public AssetCriticality getCriticality() {
                        return criticality;
                }

                @Override
                public Long getOpenFindingCount() {
                        return openFindingCount;
                }

                @Override
                public Long getCriticalFindingCount() {
                        return criticalFindingCount;
                }

                @Override
                public Long getHighFindingCount() {
                        return highFindingCount;
                }

                @Override
                public Long getMediumFindingCount() {
                        return mediumFindingCount;
                }

                @Override
                public Long getLowFindingCount() {
                        return lowFindingCount;
                }
        }
}