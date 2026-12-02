package com.securefindings.asset.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

import com.securefindings.asset.api.AssetRiskRankingResponse;
import com.securefindings.asset.domain.AssetCriticality;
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
                AssetRiskRankingProjection projection = org.mockito.Mockito.mock(AssetRiskRankingProjection.class);

                when(projection.getAssetId()).thenReturn(ASSET_ID);
                when(projection.getAssetName()).thenReturn("API de pagos");
                when(projection.getAssetIdentifier())
                                .thenReturn("https://payments.example.test");
                when(projection.getCriticality()).thenReturn(AssetCriticality.CRITICAL);
                when(projection.getOpenFindingCount()).thenReturn(4L);
                when(projection.getCriticalFindingCount()).thenReturn(2L);
                when(projection.getHighFindingCount()).thenReturn(1L);
                when(projection.getMediumFindingCount()).thenReturn(1L);
                when(projection.getLowFindingCount()).thenReturn(0L);

                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);

                when(findingRepository.findAssetRiskRankingByOrganizationId(
                                eq(ORGANIZATION_ID),
                                eq(AssetStatus.ACTIVE),
                                eq(List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS)),
                                eq(FindingSeverity.CRITICAL),
                                eq(FindingSeverity.HIGH),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.LOW),
                                any(Pageable.class)))
                                .thenAnswer(invocation -> {
                                        Pageable pageable = invocation.getArgument(7);
                                        return new PageImpl<>(
                                                        List.of(projection),
                                                        pageable,
                                                        21);
                                });

                AssetRiskRankingResponse response = rankingService.findPage(2, 10);

                assertEquals(2, response.page());
                assertEquals(10, response.size());
                assertEquals(21, response.totalElements());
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
                                eq(List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS)),
                                eq(FindingSeverity.CRITICAL),
                                eq(FindingSeverity.HIGH),
                                eq(FindingSeverity.MEDIUM),
                                eq(FindingSeverity.LOW),
                                pageableCaptor.capture());

                assertEquals(2, pageableCaptor.getValue().getPageNumber());
                assertEquals(10, pageableCaptor.getValue().getPageSize());
        }
}