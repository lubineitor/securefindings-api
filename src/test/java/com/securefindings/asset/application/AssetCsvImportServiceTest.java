package com.securefindings.asset.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.securefindings.asset.api.AssetCsvImportResponse;
import com.securefindings.asset.api.AssetCsvParser;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class AssetCsvImportServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    private static final String CSV_HEADER = "name,identifier,type,environment,criticality\r\n";

    @Mock
    private AssetRepository assetRepository;

    @Mock
    private OrganizationContext organizationContext;

    @Mock
    private AssetService assetService;

    private AssetCsvImportService importService;

    @BeforeEach
    void setUp() {
        importService = new AssetCsvImportService(
                new AssetCsvParser(),
                assetRepository,
                organizationContext,
                assetService);
    }

    @Test
    void deberiaImportarLosActivosValidados() {
        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                ORGANIZATION_ID,
                "payments-prod"))
                .thenReturn(false);
        when(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                ORGANIZATION_ID,
                "server-prod"))
                .thenReturn(false);

        when(assetService.create(
                anyString(),
                anyString(),
                any(AssetType.class),
                any(AssetEnvironment.class),
                any(AssetCriticality.class)))
                .thenAnswer(invocation -> Asset.create(
                        invocation.getArgument(0, String.class),
                        invocation.getArgument(1, String.class),
                        invocation.getArgument(2, AssetType.class),
                        invocation.getArgument(3, AssetEnvironment.class),
                        invocation.getArgument(4, AssetCriticality.class)));

        AssetCsvImportResponse response = importService.importCsv(
                csv("""
                        API de pagos,payments-prod,API,PRODUCTION,HIGH
                        Servidor principal,server-prod,SERVER,PRODUCTION,CRITICAL
                        """),
                false);

        assertEquals(2, response.importedCount());
        assertEquals(2, response.validatedCount());
        assertFalse(response.dryRun());
        assertEquals(2, response.assetIds().size());
        assertTrue(response.errors().isEmpty());

        verify(assetService).create(
                "API de pagos",
                "payments-prod",
                AssetType.API,
                AssetEnvironment.PRODUCTION,
                AssetCriticality.HIGH);
        verify(assetService).create(
                "Servidor principal",
                "server-prod",
                AssetType.SERVER,
                AssetEnvironment.PRODUCTION,
                AssetCriticality.CRITICAL);
    }

    @Test
    void deberiaValidarSinCrearActivosCuandoDryRunEstaActivo() {
        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                ORGANIZATION_ID,
                "payments-prod"))
                .thenReturn(false);

        AssetCsvImportResponse response = importService.importCsv(
                csv("API de pagos,payments-prod,API,PRODUCTION,HIGH"),
                true);

        assertEquals(0, response.importedCount());
        assertEquals(1, response.validatedCount());
        assertTrue(response.dryRun());
        assertTrue(response.assetIds().isEmpty());
        assertTrue(response.errors().isEmpty());

        verify(assetRepository)
                .existsByOrganizationIdAndIdentifierIgnoreCase(
                        ORGANIZATION_ID,
                        "payments-prod");
        verifyNoInteractions(assetService);
    }

    @Test
    void noDeberiaImportarIdentificadoresDuplicadosEnElCsv() {
        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                ORGANIZATION_ID,
                "payments-prod"))
                .thenReturn(false);

        AssetCsvImportResponse response = importService.importCsv(
                csv("""
                        Primera API,payments-prod,API,PRODUCTION,HIGH
                        Segunda API,PAYMENTS-PROD,API,STAGING,MEDIUM
                        """),
                false);

        assertEquals(0, response.importedCount());
        assertEquals(0, response.validatedCount());
        assertTrue(response.assetIds().isEmpty());
        assertEquals(1, response.errors().size());
        assertEquals(3, response.errors().get(0).rowNumber());
        assertEquals("identifier", response.errors().get(0).field());
        assertTrue(response.errors().get(0).message().contains("fila 2"));

        verify(assetRepository)
                .existsByOrganizationIdAndIdentifierIgnoreCase(
                        ORGANIZATION_ID,
                        "payments-prod");
        verifyNoInteractions(assetService);
    }

    @Test
    void noDeberiaImportarUnIdentificadorYaExistenteEnLaOrganizacion() {
        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                ORGANIZATION_ID,
                "payments-prod"))
                .thenReturn(true);

        AssetCsvImportResponse response = importService.importCsv(
                csv("API de pagos,payments-prod,API,PRODUCTION,HIGH"),
                false);

        assertEquals(0, response.importedCount());
        assertEquals(0, response.validatedCount());
        assertTrue(response.assetIds().isEmpty());
        assertEquals(1, response.errors().size());
        assertEquals(2, response.errors().get(0).rowNumber());
        assertEquals("identifier", response.errors().get(0).field());

        verifyNoInteractions(assetService);
    }

    @Test
    void noDeberiaConsultarLaOrganizacionSiElCsvTieneErroresDeFormato() {
        AssetCsvImportResponse response = importService.importCsv(
                csv("API de pagos,payments-prod,INVALID,PRODUCTION,HIGH"),
                false);

        assertEquals(0, response.importedCount());
        assertEquals(0, response.validatedCount());
        assertTrue(response.assetIds().isEmpty());
        assertEquals(1, response.errors().size());
        assertEquals("type", response.errors().get(0).field());

        verifyNoInteractions(
                organizationContext,
                assetRepository,
                assetService);
    }

    private byte[] csv(String rows) {
        return (CSV_HEADER + rows + "\r\n")
                .getBytes(StandardCharsets.UTF_8);
    }
}