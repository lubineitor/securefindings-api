package com.securefindings.asset.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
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

import com.securefindings.asset.application.AssetBulkDeleteService;
import com.securefindings.asset.application.AssetHasFindingsException;
import com.securefindings.asset.application.AssetNotFoundException;
import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetAuditAction;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.comment.persistence.FindingCommentRepository;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.organization.persistence.OrganizationRepository;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class AssetBulkDeletePersistenceIntegrationTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");
        private static final UUID OTHER_ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000901");

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
                        .withDatabaseName("securefindings_asset_bulk_delete_test")
                        .withUsername("securefindings_test")
                        .withPassword("securefindings_test");

        @DynamicPropertySource
        static void registerPostgresProperties(DynamicPropertyRegistry registry) {
                registry.add("spring.datasource.url", postgres::getJdbcUrl);
                registry.add("spring.datasource.username", postgres::getUsername);
                registry.add("spring.datasource.password", postgres::getPassword);
        }

        @Autowired
        private AssetBulkDeleteService assetBulkDeleteService;
        @Autowired
        private AssetService assetService;
        @Autowired
        private FindingService findingService;
        @Autowired
        private FindingRepository findingRepository;
        @Autowired
        private FindingAuditRepository findingAuditRepository;
        @Autowired
        private FindingCommentRepository findingCommentRepository;
        @Autowired
        private AssetRepository assetRepository;
        @Autowired
        private AssetAuditRepository assetAuditRepository;
        @Autowired
        private OrganizationRepository organizationRepository;

        @BeforeEach
        void limpiarDatos() {
                findingAuditRepository.deleteAll();
                findingCommentRepository.deleteAll();
                findingRepository.deleteAll();
                assetRepository.deleteAll();
                organizationRepository.deleteById(OTHER_ORGANIZATION_ID);
                assetAuditRepository.deleteAll();
        }

        @Test
        void deberiaEliminarElLoteYConservarLaAuditoria() {
                Asset firstAsset = crearActivo("API pagos 1", "api-payments-1");
                Asset secondAsset = crearActivo("API pagos 2", "api-payments-2");
                List<UUID> assetIds = List.of(firstAsset.id(), secondAsset.id());

                List<UUID> deletedIds = assetBulkDeleteService.delete(assetIds);

                assertEquals(assetIds, deletedIds);
                assertTrue(assetRepository.findByIdAndOrganizationId(
                                firstAsset.id(),
                                ORGANIZATION_ID).isEmpty());
                assertTrue(assetRepository.findByIdAndOrganizationId(
                                secondAsset.id(),
                                ORGANIZATION_ID).isEmpty());

                List<AssetAuditEntity> deletionEvents = assetAuditRepository.findAll().stream()
                                .filter(event -> assetIds.contains(event.getAssetId()))
                                .filter(event -> event.getAction() == AssetAuditAction.DELETED)
                                .toList();
                assertEquals(2, deletionEvents.size());
                assertEquals(
                                Set.copyOf(assetIds),
                                deletionEvents.stream()
                                                .map(event -> java.util.Objects.requireNonNull(
                                                                event,
                                                                "El evento de auditoría no puede ser nulo")
                                                                .getAssetId())
                                                .collect(java.util.stream.Collectors.toSet()));
                assertTrue(deletionEvents.stream()
                                .allMatch(event -> event.getOrganizationId().equals(ORGANIZATION_ID)));
        }

        @Test
        void noDeberiaEliminarNingunActivoSiUnoTieneHallazgos() {
                Asset cleanAsset = crearActivo("API limpia", "api-clean");
                Asset linkedAsset = crearActivo("API vinculada", "api-linked");
                Finding finding = findingService.create(
                                "Hallazgo asociado",
                                "Evita el borrado del lote",
                                FindingSeverity.HIGH,
                                linkedAsset.id());

                assertThrows(
                                AssetHasFindingsException.class,
                                () -> assetBulkDeleteService.delete(
                                                List.of(cleanAsset.id(), linkedAsset.id())));

                assertTrue(assetRepository.findByIdAndOrganizationId(
                                cleanAsset.id(),
                                ORGANIZATION_ID).isPresent());
                assertTrue(assetRepository.findByIdAndOrganizationId(
                                linkedAsset.id(),
                                ORGANIZATION_ID).isPresent());
                assertTrue(findingRepository.findByIdAndOrganizationId(
                                finding.id(),
                                ORGANIZATION_ID).isPresent());
                assertTrue(assetAuditRepository.findAll().stream()
                                .filter(event -> Set.of(cleanAsset.id(), linkedAsset.id())
                                                .contains(event.getAssetId()))
                                .noneMatch(event -> event.getAction() == AssetAuditAction.DELETED));
        }

        @Test
        void noDeberiaEliminarActivosSiFaltaUnoEnLaOrganizacion() {
                Asset ownAsset = crearActivo("API propia", "api-own");
                UUID unknownAssetId = UUID.randomUUID();

                assertThrows(
                                AssetNotFoundException.class,
                                () -> assetBulkDeleteService.delete(
                                                List.of(ownAsset.id(), unknownAssetId)));

                assertTrue(assetRepository.findByIdAndOrganizationId(
                                ownAsset.id(),
                                ORGANIZATION_ID).isPresent());
                assertTrue(assetAuditRepository.findAll().stream()
                                .filter(event -> event.getAssetId().equals(ownAsset.id()))
                                .noneMatch(event -> event.getAction() == AssetAuditAction.DELETED));
        }

        private Asset crearActivo(String name, String identifier) {
                return assetService.create(
                                name,
                                identifier,
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);
        }
}
