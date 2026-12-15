package com.securefindings.asset.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.securefindings.asset.api.AssetCsvImportResponse;
import com.securefindings.asset.application.AssetCsvImportService;
import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.AssetAuditAction;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class AssetCsvImportPersistenceIntegrationTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private static final String CSV_HEADER = "name,identifier,type,environment,criticality\r\n";

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
                        .withDatabaseName("securefindings_asset_csv_test")
                        .withUsername("securefindings_test")
                        .withPassword("securefindings_test");

        @DynamicPropertySource
        static void registerPostgresProperties(DynamicPropertyRegistry registry) {
                registry.add("spring.datasource.url", postgres::getJdbcUrl);
                registry.add("spring.datasource.username", postgres::getUsername);
                registry.add("spring.datasource.password", postgres::getPassword);
        }

        @Autowired
        private AssetCsvImportService importService;

        @Autowired
        private AssetService assetService;

        @Autowired
        private AssetRepository assetRepository;

        @Autowired
        private AssetAuditRepository assetAuditRepository;

        @BeforeEach
        void limpiarDatos() {
                assetAuditRepository.deleteAll();
                assetRepository.deleteAll();
        }

        @Test
        void deberiaPersistirLosActivosYUnEventoDeAuditoriaPorActivo() {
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
                assertEquals(2L, assetRepository.count());
                assertEquals(2L, assetAuditRepository.count());

                for (UUID assetId : response.assetIds()) {
                        AssetEntity asset = assetRepository
                                        .findByIdAndOrganizationId(assetId, ORGANIZATION_ID)
                                        .orElseThrow();

                        assertEquals(ORGANIZATION_ID, asset.getOrganizationId());

                        var events = assetAuditRepository
                                        .findByAssetIdAndOrganizationIdOrderByOccurredAtAscIdAsc(
                                                        assetId,
                                                        ORGANIZATION_ID,
                                                        org.springframework.data.domain.PageRequest.of(0, 10));

                        assertEquals(1L, events.getTotalElements());

                        AssetAuditEntity event = Objects.requireNonNull(
                                        events.getContent().get(0),
                                        "El repositorio devolvió un evento nulo");

                        assertEquals(AssetAuditAction.CREATED, event.getAction());
                        assertEquals(ORGANIZATION_ID, event.getOrganizationId());
                        assertEquals("system", event.getActor());
                }
        }

        @Test
        void noDeberiaPersistirActivosNiAuditoriaEnDryRun() {
                AssetCsvImportResponse response = importService.importCsv(
                                csv("API de pagos,payments-prod,API,PRODUCTION,HIGH"),
                                true);

                assertEquals(0, response.importedCount());
                assertEquals(1, response.validatedCount());
                assertTrue(response.dryRun());
                assertTrue(response.assetIds().isEmpty());
                assertTrue(response.errors().isEmpty());
                assertEquals(0L, assetRepository.count());
                assertEquals(0L, assetAuditRepository.count());
        }

        @Test
        void noDeberiaCrearNingunActivoSiUnaFilaTieneUnIdentificadorExistente() {
                var existingAsset = assetService.create(
                                "Activo existente",
                                "taken-id",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                AssetCsvImportResponse response = importService.importCsv(
                                csv("""
                                                Nuevo activo,new-id,SERVER,STAGING,MEDIUM
                                                Activo duplicado,taken-id,API,PRODUCTION,HIGH
                                                """),
                                false);

                assertEquals(0, response.importedCount());
                assertEquals(0, response.validatedCount());
                assertFalse(response.dryRun());
                assertTrue(response.assetIds().isEmpty());
                assertEquals(1, response.errors().size());
                assertEquals(3, response.errors().get(0).rowNumber());
                assertEquals("identifier", response.errors().get(0).field());

                assertEquals(1L, assetRepository.count());
                assertEquals(1L, assetAuditRepository.count());
                assertTrue(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                                ORGANIZATION_ID,
                                "taken-id"));
                assertFalse(assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                                ORGANIZATION_ID,
                                "new-id"));

                var existingEvents = assetAuditRepository
                                .findByAssetIdAndOrganizationIdOrderByOccurredAtAscIdAsc(
                                                existingAsset.id(),
                                                ORGANIZATION_ID,
                                                org.springframework.data.domain.PageRequest.of(0, 10));

                assertEquals(1L, existingEvents.getTotalElements());
        }

        private byte[] csv(String rows) {
                return (CSV_HEADER + rows + "\r\n")
                                .getBytes(StandardCharsets.UTF_8);
        }
}