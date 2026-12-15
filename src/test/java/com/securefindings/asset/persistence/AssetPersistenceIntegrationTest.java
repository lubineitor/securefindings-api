package com.securefindings.asset.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.securefindings.asset.application.AssetNotFoundException;
import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetAuditAction;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetSummary;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.comment.persistence.FindingCommentRepository;
import com.securefindings.finding.api.FindingSortDirection;
import com.securefindings.finding.api.FindingSortField;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.organization.domain.Organization;
import com.securefindings.organization.persistence.OrganizationEntity;
import com.securefindings.organization.persistence.OrganizationRepository;
import com.securefindings.security.RequestCorrelationFilter;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class AssetPersistenceIntegrationTest {

        private static final UUID SYSTEM_ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private static final UUID OTHER_ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000901");

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
                        .withDatabaseName("securefindings_assets_test")
                        .withUsername("securefindings_test")
                        .withPassword("securefindings_test");

        @DynamicPropertySource
        static void registerPostgresProperties(
                        DynamicPropertyRegistry registry) {

                registry.add("spring.datasource.url", postgres::getJdbcUrl);
                registry.add("spring.datasource.username", postgres::getUsername);
                registry.add("spring.datasource.password", postgres::getPassword);
        }

        @Autowired
        private AssetService assetService;

        @Autowired
        private AssetRepository assetRepository;

        @Autowired
        private FindingService findingService;

        @Autowired
        private FindingRepository findingRepository;

        @Autowired
        private FindingAuditRepository findingAuditRepository;

        @Autowired
        private FindingCommentRepository findingCommentRepository;

        @Autowired
        private OrganizationRepository organizationRepository;

        @Autowired
        private AssetAuditRepository assetAuditRepository;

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
        void deberiaPersistirActivoAsociarloYFiltrarHallazgosEnPostgres() {
                Asset asset = assetService.create(
                                "API de pagos",
                                "https://payments.example.test",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                Finding finding = findingService.create(
                                "SQL Injection",
                                "Consulta sin parámetros",
                                FindingSeverity.HIGH,
                                asset.id());

                assertEquals(asset.id(), finding.assetId());
                assertEquals(
                                asset.id(),
                                findingRepository.findByIdAndOrganizationId(
                                                finding.id(),
                                                SYSTEM_ORGANIZATION_ID)
                                                .orElseThrow()
                                                .getAssetId());

                var filtered = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                null,
                                null,
                                asset.id());

                assertEquals(1, filtered.getTotalElements());
                assertEquals(finding.id(), filtered.getContent().getFirst().id());
        }

        @Test
        void deberiaListarActivosPorFiltrosSinMezclarOrganizaciones() {
                Asset currentAsset = assetService.create(
                                "API pagos",
                                "payments-api",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                saveOtherOrganization();

                Asset otherAsset = Asset.create(
                                "API pagos de otro tenant",
                                "payments-api",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                assetRepository.saveAndFlush(
                                new AssetEntity(otherAsset, OTHER_ORGANIZATION_ID));

                var page = assetService.findPage(
                                0,
                                20,
                                "PAYMENTS",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH,
                                null);

                assertEquals(1, page.getTotalElements());
                assertEquals(currentAsset.id(), page.getContent().getFirst().id());
        }

        @Test
        void deberiaResumirActivosPorCategoriaSinMezclarOrganizaciones() {
                assetService.create(
                                "API resumen",
                                "summary-api",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                Asset archivedServer = assetService.create(
                                "Servidor resumen",
                                "summary-server",
                                AssetType.SERVER,
                                AssetEnvironment.STAGING,
                                AssetCriticality.CRITICAL);

                assetService.update(
                                archivedServer.id(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                AssetStatus.ARCHIVED);

                saveOtherOrganization();

                Asset foreignAsset = Asset.create(
                                "Activo de otra organización",
                                "foreign-summary-asset",
                                AssetType.DATABASE,
                                AssetEnvironment.TEST,
                                AssetCriticality.LOW);
                assetRepository.saveAndFlush(
                                new AssetEntity(foreignAsset, OTHER_ORGANIZATION_ID));

                AssetSummary summary = assetService.getSummary();

                assertEquals(2L, summary.total());
                assertEquals(1L, summary.byStatus().get(AssetStatus.ACTIVE));
                assertEquals(1L, summary.byStatus().get(AssetStatus.ARCHIVED));
                assertEquals(1L, summary.byType().get(AssetType.API));
                assertEquals(1L, summary.byType().get(AssetType.SERVER));
                assertEquals(0L, summary.byType().get(AssetType.DATABASE));
                assertEquals(1L, summary.byEnvironment().get(AssetEnvironment.PRODUCTION));
                assertEquals(1L, summary.byEnvironment().get(AssetEnvironment.STAGING));
                assertEquals(1L, summary.byCriticality().get(AssetCriticality.HIGH));
                assertEquals(1L, summary.byCriticality().get(AssetCriticality.CRITICAL));

                AssetSummary futureSummary = assetService.getSummary(
                                Instant.parse("2099-01-01T00:00:00Z"),
                                Instant.parse("2099-01-02T00:00:00Z"));

                assertEquals(0L, futureSummary.total());
        }

        @Test
        void noDeberiaPermitirAsociarUnActivoDeOtraOrganizacion() {
                saveOtherOrganization();

                Asset otherAsset = Asset.create(
                                "API de otra organización",
                                "https://other.example.test",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                assetRepository.saveAndFlush(
                                new AssetEntity(otherAsset, OTHER_ORGANIZATION_ID));

                assertThrows(
                                AssetNotFoundException.class,
                                () -> findingService.create(
                                                "Hallazgo aislado",
                                                "No debe acceder al activo de otro tenant",
                                                FindingSeverity.HIGH,
                                                otherAsset.id()));
        }

        @Test
        void laBaseDeDatosDebeRechazarUnaRelacionEntreOrganizacionesDistintas() {
                saveOtherOrganization();

                Asset otherAsset = Asset.create(
                                "API de otra organización",
                                "https://other-db.example.test",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                assetRepository.saveAndFlush(
                                new AssetEntity(otherAsset, OTHER_ORGANIZATION_ID));

                Instant now = Instant.parse("2026-10-01T10:00:00Z");

                Finding invalidFinding = new Finding(
                                UUID.randomUUID(),
                                "Relación inválida",
                                "El activo pertenece a otra organización",
                                FindingSeverity.HIGH,
                                FindingStatus.OPEN,
                                now,
                                now,
                                otherAsset.id());

                assertThrows(
                                DataIntegrityViolationException.class,
                                () -> findingRepository.saveAndFlush(
                                                new FindingEntity(
                                                                invalidFinding,
                                                                SYSTEM_ORGANIZATION_ID)));
        }

        @Test
        void deberiaAplicarLaUnicidadDelIdentificadorSinDistinguirMayusculas() {
                assetService.create(
                                "API de pagos",
                                "PAYMENTS-API",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                assertTrue(
                                assetRepository.existsByOrganizationIdAndIdentifierIgnoreCase(
                                                SYSTEM_ORGANIZATION_ID,
                                                "payments-api"));

                assertThrows(
                                com.securefindings.asset.application.AssetIdentifierAlreadyExistsException.class,
                                () -> assetService.create(
                                                "Otra API de pagos",
                                                "payments-api",
                                                AssetType.API,
                                                AssetEnvironment.STAGING,
                                                AssetCriticality.MEDIUM));
        }

        @Test
        void deberiaConservarLaAuditoriaDelActivoAunqueSeElimine() {
                MDC.put(RequestCorrelationFilter.MDC_KEY, "asset-audit-test-123");

                try {
                        Asset asset = assetService.create(
                                        "API de pagos",
                                        "https://asset-audit.example.test",
                                        AssetType.API,
                                        AssetEnvironment.PRODUCTION,
                                        AssetCriticality.HIGH);

                        assetService.update(
                                        asset.id(),
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        AssetStatus.ARCHIVED);

                        assetService.delete(asset.id());

                        var events = assetAuditRepository
                                        .findByAssetIdAndOrganizationIdOrderByOccurredAtAscIdAsc(
                                                        asset.id(),
                                                        SYSTEM_ORGANIZATION_ID,
                                                        PageRequest.of(0, 10));

                        Set<AssetAuditAction> actions = Set.copyOf(
                                        events.getContent()
                                                        .stream()
                                                        .map(event -> Objects.requireNonNull(
                                                                        event,
                                                                        "El repositorio devolvió un evento nulo")
                                                                        .getAction())
                                                        .toList());

                        assertEquals(3L, events.getTotalElements());
                        assertEquals(
                                        Set.of(
                                                        AssetAuditAction.CREATED,
                                                        AssetAuditAction.ARCHIVED,
                                                        AssetAuditAction.DELETED),
                                        actions);

                        for (AssetAuditEntity event : events.getContent()) {
                                AssetAuditEntity checkedEvent = Objects.requireNonNull(
                                                event,
                                                "El repositorio devolvió un evento nulo");

                                assertEquals(SYSTEM_ORGANIZATION_ID, checkedEvent.getOrganizationId());
                                assertEquals("system", checkedEvent.getActor());
                                assertEquals("asset-audit-test-123", checkedEvent.getRequestId());
                        }

                        assertEquals(3, events.getTotalElements());
                        assertTrue(actions.contains(AssetAuditAction.CREATED));
                        assertTrue(actions.contains(AssetAuditAction.ARCHIVED));
                        assertTrue(actions.contains(AssetAuditAction.DELETED));

                        for (AssetAuditEntity event : events.getContent()) {
                                assertEquals(SYSTEM_ORGANIZATION_ID, event.getOrganizationId());
                                assertEquals("system", event.getActor());
                                assertEquals("asset-audit-test-123", event.getRequestId());
                        }
                } finally {
                        MDC.remove(RequestCorrelationFilter.MDC_KEY);
                }
        }

        private void saveOtherOrganization() {
                Organization organization = new Organization(
                                OTHER_ORGANIZATION_ID,
                                "Organización de prueba de activos",
                                "activos-prueba",
                                Instant.parse("2026-10-01T10:00:00Z"));

                organizationRepository.saveAndFlush(
                                new OrganizationEntity(organization));
        }
}