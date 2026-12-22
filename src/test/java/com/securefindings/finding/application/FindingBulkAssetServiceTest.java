package com.securefindings.finding.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.asset.application.AssetArchivedException;
import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingBulkAssetServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");
    private static final UUID ASSET_ID = UUID.fromString(
            "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");
    private static final Instant CREATED_AT = Instant.parse(
            "2026-11-01T10:00:00Z");

    @Mock
    private FindingRepository findingRepository;
    @Mock
    private FindingService findingService;
    @Mock
    private AssetService assetService;
    @Mock
    private OrganizationContext organizationContext;

    private FindingBulkAssetService bulkAssetService;

    @BeforeEach
    void setUp() {
        bulkAssetService = new FindingBulkAssetService(
                findingRepository,
                findingService,
                assetService,
                organizationContext);
    }

    @Test
    void deberiaAsociarElActivoEnElOrdenSolicitado() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        Finding first = finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH);
        Finding second = finding(SECOND_ID, "Segundo hallazgo", FindingSeverity.MEDIUM);
        when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new FindingEntity(second, ORGANIZATION_ID),
                        new FindingEntity(first, ORGANIZATION_ID)));
        when(assetService.getById(ASSET_ID)).thenReturn(asset(AssetStatus.ACTIVE));
        when(findingService.updateAsset(FIRST_ID, ASSET_ID))
                .thenReturn(first.withAssetId(ASSET_ID));
        when(findingService.updateAsset(SECOND_ID, ASSET_ID))
                .thenReturn(second.withAssetId(ASSET_ID));

        List<Finding> result = bulkAssetService.updateAsset(requestedIds, ASSET_ID);

        assertEquals(2, result.size());
        assertEquals(FIRST_ID, result.get(0).id());
        assertEquals(SECOND_ID, result.get(1).id());
        assertEquals(ASSET_ID, result.get(0).assetId());
        assertEquals(ASSET_ID, result.get(1).assetId());
        verify(assetService).getById(ASSET_ID);
        verify(findingService).updateAsset(FIRST_ID, ASSET_ID);
        verify(findingService).updateAsset(SECOND_ID, ASSET_ID);
    }

    @Test
    void deberiaDesvincularLosHallazgosSinConsultarActivos() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        Finding first = finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH)
                .withAssetId(ASSET_ID);
        Finding second = finding(SECOND_ID, "Segundo hallazgo", FindingSeverity.MEDIUM)
                .withAssetId(ASSET_ID);
        when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new FindingEntity(first, ORGANIZATION_ID),
                        new FindingEntity(second, ORGANIZATION_ID)));
        when(findingService.updateAsset(FIRST_ID, null))
                .thenReturn(first.withAssetId(null));
        when(findingService.updateAsset(SECOND_ID, null))
                .thenReturn(second.withAssetId(null));

        List<Finding> result = bulkAssetService.updateAsset(requestedIds, null);

        assertNull(result.get(0).assetId());
        assertNull(result.get(1).assetId());
        verify(findingService).updateAsset(FIRST_ID, null);
        verify(findingService).updateAsset(SECOND_ID, null);
        verifyNoInteractions(assetService);
    }

    @Test
    void noDeberiaActualizarSiElActivoEstaArchivado() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(
                        new FindingEntity(
                                finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH),
                                ORGANIZATION_ID),
                        new FindingEntity(
                                finding(SECOND_ID, "Segundo hallazgo", FindingSeverity.MEDIUM),
                                ORGANIZATION_ID)));
        when(assetService.getById(ASSET_ID)).thenReturn(asset(AssetStatus.ARCHIVED));

        assertThrows(
                AssetArchivedException.class,
                () -> bulkAssetService.updateAsset(requestedIds, ASSET_ID));

        verifyNoInteractions(findingService);
    }

    @Test
    void noDeberiaActualizarSiFaltaUnHallazgoDeLaOrganizacion() {
        List<UUID> requestedIds = List.of(FIRST_ID, SECOND_ID);
        when(organizationContext.currentOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(findingRepository.findAllByIdsAndOrganizationId(
                requestedIds,
                ORGANIZATION_ID))
                .thenReturn(List.of(new FindingEntity(
                        finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH),
                        ORGANIZATION_ID)));

        assertThrows(
                FindingNotFoundException.class,
                () -> bulkAssetService.updateAsset(requestedIds, ASSET_ID));

        verifyNoInteractions(findingService, assetService);
    }

    @Test
    void noDeberiaConsultarServiciosSiHayIdsDuplicados() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bulkAssetService.updateAsset(List.of(FIRST_ID, FIRST_ID), ASSET_ID));

        verifyNoInteractions(
                organizationContext,
                findingRepository,
                findingService,
                assetService);
    }

    private Asset asset(AssetStatus status) {
        return new Asset(
                ASSET_ID,
                "API de pagos",
                "payments-api",
                AssetType.API,
                AssetEnvironment.PRODUCTION,
                AssetCriticality.HIGH,
                status,
                CREATED_AT,
                CREATED_AT);
    }

    private Finding finding(UUID id, String title, FindingSeverity severity) {
        return new Finding(
                id,
                title,
                "Descripción del hallazgo",
                severity,
                FindingStatus.OPEN,
                CREATED_AT,
                CREATED_AT,
                null,
                null);
    }
}
