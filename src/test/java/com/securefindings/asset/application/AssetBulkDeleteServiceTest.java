package com.securefindings.asset.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class AssetBulkDeleteServiceTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");
        private static final UUID FIRST_ASSET_ID = UUID.fromString(
                        "11111111-1111-1111-1111-111111111111");
        private static final UUID SECOND_ASSET_ID = UUID.fromString(
                        "22222222-2222-2222-2222-222222222222");
        private static final Instant CREATED_AT = Instant.parse("2026-11-01T10:00:00Z");

        @Mock
        private AssetRepository assetRepository;
        @Mock
        private FindingRepository findingRepository;
        @Mock
        private AssetService assetService;
        @Mock
        private OrganizationContext organizationContext;

        private AssetBulkDeleteService service;

        @BeforeEach
        void setUp() {
                service = new AssetBulkDeleteService(
                                assetRepository,
                                findingRepository,
                                assetService,
                                organizationContext);
        }

        @Test
        void deberiaEliminarLosActivosEnElOrdenSolicitado() {
                List<UUID> assetIds = List.of(FIRST_ASSET_ID, SECOND_ASSET_ID);
                when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
                when(assetRepository.findAllByIdsAndOrganizationId(assetIds, ORGANIZATION_ID))
                                .thenReturn(List.of(
                                                new AssetEntity(asset(FIRST_ASSET_ID), ORGANIZATION_ID),
                                                new AssetEntity(asset(SECOND_ASSET_ID), ORGANIZATION_ID)));
                when(findingRepository.existsByOrganizationIdAndAssetId(
                                ORGANIZATION_ID,
                                FIRST_ASSET_ID))
                                .thenReturn(false);
                when(findingRepository.existsByOrganizationIdAndAssetId(
                                ORGANIZATION_ID,
                                SECOND_ASSET_ID))
                                .thenReturn(false);

                List<UUID> deletedIds = service.delete(assetIds);

                assertEquals(assetIds, deletedIds);
                InOrder deletionOrder = inOrder(assetService);
                deletionOrder.verify(assetService).delete(FIRST_ASSET_ID);
                deletionOrder.verify(assetService).delete(SECOND_ASSET_ID);
        }

        @Test
        void noDeberiaEliminarSiFaltaUnActivoDeLaOrganizacion() {
                UUID missingAssetId = UUID.fromString(
                                "33333333-3333-3333-3333-333333333333");
                List<UUID> assetIds = List.of(FIRST_ASSET_ID, missingAssetId);
                when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
                when(assetRepository.findAllByIdsAndOrganizationId(assetIds, ORGANIZATION_ID))
                                .thenReturn(List.of(
                                                new AssetEntity(asset(FIRST_ASSET_ID), ORGANIZATION_ID)));

                AssetNotFoundException exception = assertThrows(
                                AssetNotFoundException.class,
                                () -> service.delete(assetIds));

                assertEquals(missingAssetId, exception.assetId());
                verifyNoInteractions(assetService);
                verifyNoInteractions(findingRepository);
        }

        @Test
        void noDeberiaEliminarSiUnActivoTieneHallazgosAsociados() {
                List<UUID> assetIds = List.of(FIRST_ASSET_ID, SECOND_ASSET_ID);
                when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
                when(assetRepository.findAllByIdsAndOrganizationId(assetIds, ORGANIZATION_ID))
                                .thenReturn(List.of(
                                                new AssetEntity(asset(FIRST_ASSET_ID), ORGANIZATION_ID),
                                                new AssetEntity(asset(SECOND_ASSET_ID), ORGANIZATION_ID)));
                when(findingRepository.existsByOrganizationIdAndAssetId(
                                ORGANIZATION_ID,
                                FIRST_ASSET_ID))
                                .thenReturn(false);
                when(findingRepository.existsByOrganizationIdAndAssetId(
                                ORGANIZATION_ID,
                                SECOND_ASSET_ID))
                                .thenReturn(true);

                AssetHasFindingsException exception = assertThrows(
                                AssetHasFindingsException.class,
                                () -> service.delete(assetIds));

                assertEquals(SECOND_ASSET_ID, exception.assetId());
                verifyNoInteractions(assetService);
        }

        @Test
        void deberiaRechazarIdentificadoresDuplicadosAntesDeConsultar() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.delete(List.of(FIRST_ASSET_ID, FIRST_ASSET_ID)));

                verifyNoInteractions(
                                assetRepository,
                                findingRepository,
                                assetService,
                                organizationContext);
        }

        @Test
        void deberiaRechazarIdentificadoresNulosAntesDeConsultar() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.delete(Arrays.asList(FIRST_ASSET_ID, null)));

                verifyNoInteractions(
                                assetRepository,
                                findingRepository,
                                assetService,
                                organizationContext);
        }

        @Test
        void deberiaRechazarMasDeCienActivosAntesDeConsultar() {
                List<UUID> assetIds = IntStream.range(0, 101)
                                .mapToObj(index -> UUID.randomUUID())
                                .toList();

                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.delete(assetIds));

                verifyNoInteractions(
                                assetRepository,
                                findingRepository,
                                assetService,
                                organizationContext);
        }

        private Asset asset(UUID id) {
                return new Asset(
                                id,
                                "API de pagos",
                                "api-" + id,
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH,
                                AssetStatus.ACTIVE,
                                CREATED_AT,
                                CREATED_AT);
        }
}
