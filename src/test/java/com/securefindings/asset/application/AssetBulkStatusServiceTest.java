package com.securefindings.asset.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetAuditAction;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class AssetBulkStatusServiceTest {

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
    private OrganizationContext organizationContext;

    @Mock
    private AssetAuditService assetAuditService;

    private AssetBulkStatusService service;

    @BeforeEach
    void setUp() {
        service = new AssetBulkStatusService(
                assetRepository,
                organizationContext,
                assetAuditService);
    }

    @Test
    void deberiaArchivarLosActivosYAuditarSoloLosQueCambian() {
        Asset activeAsset = asset(
                FIRST_ASSET_ID,
                AssetStatus.ACTIVE);

        Asset archivedAsset = asset(
                SECOND_ASSET_ID,
                AssetStatus.ARCHIVED);

        List<UUID> assetIds = List.of(FIRST_ASSET_ID, SECOND_ASSET_ID);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(assetRepository.findAllByIdsAndOrganizationId(
                assetIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new AssetEntity(
                                activeAsset,
                                ORGANIZATION_ID),
                        new AssetEntity(
                                archivedAsset,
                                ORGANIZATION_ID)));

        when(assetRepository.saveAndFlush(any(AssetEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<Asset> result = service.updateStatuses(
                assetIds,
                AssetStatus.ARCHIVED);

        assertEquals(1, result.size());
        assertEquals(FIRST_ASSET_ID, result.get(0).id());
        assertEquals(AssetStatus.ARCHIVED, result.get(0).status());

        verify(assetAuditService).register(
                FIRST_ASSET_ID,
                AssetAuditAction.ARCHIVED);
        verify(assetAuditService, never()).register(
                SECOND_ASSET_ID,
                AssetAuditAction.ARCHIVED);
    }

    @Test
    void deberiaReactivarUnActivoYRegistrarLaAccionRestored() {
        Asset archivedAsset = asset(
                FIRST_ASSET_ID,
                AssetStatus.ARCHIVED);

        List<UUID> assetIds = List.of(FIRST_ASSET_ID);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(assetRepository.findAllByIdsAndOrganizationId(
                assetIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new AssetEntity(
                                archivedAsset,
                                ORGANIZATION_ID)));

        when(assetRepository.saveAndFlush(any(AssetEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<Asset> result = service.updateStatuses(
                assetIds,
                AssetStatus.ACTIVE);

        assertEquals(1, result.size());
        assertEquals(AssetStatus.ACTIVE, result.get(0).status());

        verify(assetAuditService).register(
                FIRST_ASSET_ID,
                AssetAuditAction.RESTORED);
    }

    @Test
    void noDeberiaEscribirSiFaltaUnActivoDeLaOrganizacion() {
        UUID missingAssetId = UUID.fromString(
                "33333333-3333-3333-3333-333333333333");

        List<UUID> assetIds = List.of(FIRST_ASSET_ID, missingAssetId);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);

        when(assetRepository.findAllByIdsAndOrganizationId(
                assetIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new AssetEntity(
                                asset(
                                        FIRST_ASSET_ID,
                                        AssetStatus.ACTIVE),
                                ORGANIZATION_ID)));

        AssetNotFoundException exception = assertThrows(
                AssetNotFoundException.class,
                () -> service.updateStatuses(
                        assetIds,
                        AssetStatus.ARCHIVED));

        assertEquals(missingAssetId, exception.assetId());
        verify(assetRepository, never())
                .saveAndFlush(any(AssetEntity.class));
        verifyNoInteractions(assetAuditService);
    }

    @Test
    void deberiaRechazarIdentificadoresDuplicadosAntesDeConsultar()
            throws Exception {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.updateStatuses(
                        List.of(
                                FIRST_ASSET_ID,
                                FIRST_ASSET_ID),
                        AssetStatus.ARCHIVED));

        verifyNoInteractions(
                assetRepository,
                organizationContext,
                assetAuditService);
    }

    @Test
    void deberiaRechazarMasDeCienActivosAntesDeConsultar() {
        List<UUID> assetIds = IntStream.range(0, 101)
                .mapToObj(index -> UUID.randomUUID())
                .toList();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.updateStatuses(
                        assetIds,
                        AssetStatus.ARCHIVED));

        verifyNoInteractions(
                assetRepository,
                organizationContext,
                assetAuditService);
    }

    private Asset asset(UUID id, AssetStatus status) {
        return new Asset(
                id,
                "API de pagos",
                "api-" + id,
                AssetType.API,
                AssetEnvironment.PRODUCTION,
                AssetCriticality.HIGH,
                status,
                CREATED_AT,
                CREATED_AT);
    }
}