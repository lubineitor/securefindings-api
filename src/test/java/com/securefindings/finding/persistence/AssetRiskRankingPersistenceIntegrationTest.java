package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.organization.domain.Organization;
import com.securefindings.organization.persistence.OrganizationEntity;
import com.securefindings.organization.persistence.OrganizationRepository;

@Testcontainers
@SpringBootTest
class AssetRiskRankingPersistenceIntegrationTest {

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer(
                        "postgres:17-alpine")
                        .withDatabaseName("securefindings_risk_ranking_test")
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
        private FindingRepository findingRepository;

        @Autowired
        private AssetRepository assetRepository;

        @Autowired
        private OrganizationRepository organizationRepository;

        @Test
        void deberiaOrdenarElRankingPorSeveridadYRespetarLaOrganizacion() {
                UUID organizationId = crearOrganizacion("Ranking principal");
                UUID otherOrganizationId = crearOrganizacion("Ranking externo");

                UUID paymentsAssetId = guardarActivo(
                                organizationId,
                                "API de pagos",
                                AssetCriticality.CRITICAL,
                                AssetStatus.ACTIVE);

                UUID portalAssetId = guardarActivo(
                                organizationId,
                                "Portal de clientes",
                                AssetCriticality.HIGH,
                                AssetStatus.ACTIVE);

                UUID emptyAssetId = guardarActivo(
                                organizationId,
                                "Activo sin hallazgos abiertos",
                                AssetCriticality.MEDIUM,
                                AssetStatus.ACTIVE);

                UUID archivedAssetId = guardarActivo(
                                organizationId,
                                "Activo archivado",
                                AssetCriticality.CRITICAL,
                                AssetStatus.ARCHIVED);

                UUID otherOrganizationAssetId = guardarActivo(
                                otherOrganizationId,
                                "Activo de otra organización",
                                AssetCriticality.CRITICAL,
                                AssetStatus.ACTIVE);

                guardarHallazgo(
                                organizationId,
                                paymentsAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                guardarHallazgo(
                                organizationId,
                                paymentsAssetId,
                                FindingSeverity.HIGH,
                                FindingStatus.IN_PROGRESS);

                guardarHallazgo(
                                organizationId,
                                paymentsAssetId,
                                FindingSeverity.LOW,
                                FindingStatus.RESOLVED);

                guardarHallazgo(
                                organizationId,
                                portalAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                guardarHallazgo(
                                organizationId,
                                archivedAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                guardarHallazgo(
                                otherOrganizationId,
                                otherOrganizationAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                Page<FindingRepository.AssetRiskRankingProjection> firstPage = consultarRanking(organizationId, 0);

                assertEquals(2, firstPage.getTotalElements());
                assertEquals(2, firstPage.getTotalPages());
                assertEquals(1, firstPage.getContent().size());

                FindingRepository.AssetRiskRankingProjection first = firstPage.getContent().get(0);

                assertEquals(paymentsAssetId, first.getAssetId());
                assertEquals("API de pagos", first.getAssetName());
                assertEquals(2L, first.getOpenFindingCount());
                assertEquals(1L, first.getCriticalFindingCount());
                assertEquals(1L, first.getHighFindingCount());
                assertEquals(0L, first.getMediumFindingCount());
                assertEquals(0L, first.getLowFindingCount());

                Page<FindingRepository.AssetRiskRankingProjection> secondPage = consultarRanking(organizationId, 1);

                FindingRepository.AssetRiskRankingProjection second = secondPage.getContent().get(0);

                assertEquals(portalAssetId, second.getAssetId());
                assertEquals("Portal de clientes", second.getAssetName());
                assertEquals(1L, second.getOpenFindingCount());
                assertEquals(1L, second.getCriticalFindingCount());

                // Mantiene explícito que estos activos no deben aparecer en el ranking.
                assertEquals(false, first.getAssetId().equals(emptyAssetId));
                assertEquals(false, second.getAssetId().equals(archivedAssetId));
                assertEquals(false, second.getAssetId().equals(otherOrganizationAssetId));
        }

        private Page<FindingRepository.AssetRiskRankingProjection> consultarRanking(
                        UUID organizationId,
                        int page) {

                return findingRepository.findAssetRiskRankingByOrganizationId(
                                organizationId,
                                AssetStatus.ACTIVE,
                                null,
                                null,
                                List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS),
                                FindingSeverity.CRITICAL,
                                FindingSeverity.HIGH,
                                FindingSeverity.MEDIUM,
                                FindingSeverity.LOW,
                                PageRequest.of(page, 1));
        }

        private UUID crearOrganizacion(String name) {
                UUID id = UUID.randomUUID();
                String slug = "risk-" + id.toString().replace("-", "");

                Organization organization = new Organization(
                                id,
                                name,
                                slug,
                                Instant.now());

                return organizationRepository
                                .save(new OrganizationEntity(organization))
                                .getId();
        }

        private void guardarHallazgo(
                        UUID organizationId,
                        UUID assetId,
                        FindingSeverity severity,
                        FindingStatus status) {

                Instant now = Instant.now();

                Finding finding = new Finding(
                                UUID.randomUUID(),
                                "Hallazgo " + UUID.randomUUID(),
                                "Hallazgo de prueba para el ranking",
                                severity,
                                status,
                                now,
                                now,
                                assetId,
                                null);

                findingRepository.save(new FindingEntity(finding, organizationId));
        }

        @Test
        void deberiaFiltrarElRankingPorEntornoYCriticidad() {
                UUID organizationId = crearOrganizacion("Ranking filtrado");

                UUID productionCriticalAssetId = guardarActivo(
                                organizationId,
                                "API crítica de producción",
                                AssetCriticality.CRITICAL,
                                AssetStatus.ACTIVE,
                                AssetEnvironment.PRODUCTION);

                UUID stagingCriticalAssetId = guardarActivo(
                                organizationId,
                                "API crítica de pruebas",
                                AssetCriticality.CRITICAL,
                                AssetStatus.ACTIVE,
                                AssetEnvironment.STAGING);

                UUID productionHighAssetId = guardarActivo(
                                organizationId,
                                "API de producción de criticidad alta",
                                AssetCriticality.HIGH,
                                AssetStatus.ACTIVE,
                                AssetEnvironment.PRODUCTION);

                guardarHallazgo(
                                organizationId,
                                productionCriticalAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                guardarHallazgo(
                                organizationId,
                                stagingCriticalAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                guardarHallazgo(
                                organizationId,
                                productionHighAssetId,
                                FindingSeverity.CRITICAL,
                                FindingStatus.OPEN);

                Page<FindingRepository.AssetRiskRankingProjection> result = findingRepository
                                .findAssetRiskRankingByOrganizationId(
                                                organizationId,
                                                AssetStatus.ACTIVE,
                                                AssetEnvironment.PRODUCTION,
                                                AssetCriticality.CRITICAL,
                                                List.of(FindingStatus.OPEN, FindingStatus.IN_PROGRESS),
                                                FindingSeverity.CRITICAL,
                                                FindingSeverity.HIGH,
                                                FindingSeverity.MEDIUM,
                                                FindingSeverity.LOW,
                                                PageRequest.of(0, 10));

                assertEquals(1, result.getTotalElements());
                assertEquals(
                                productionCriticalAssetId,
                                result.getContent().get(0).getAssetId());
        }

        private UUID guardarActivo(
                        UUID organizationId,
                        String name,
                        AssetCriticality criticality,
                        AssetStatus status) {
                return guardarActivo(
                                organizationId,
                                name,
                                criticality,
                                status,
                                AssetEnvironment.PRODUCTION);
        }

        private UUID guardarActivo(
                        UUID organizationId,
                        String name,
                        AssetCriticality criticality,
                        AssetStatus status,
                        AssetEnvironment environment) {

                Instant now = Instant.now();

                Asset asset = new Asset(
                                UUID.randomUUID(),
                                name,
                                "risk-" + UUID.randomUUID() + ".example.test",
                                AssetType.API,
                                environment,
                                criticality,
                                status,
                                now,
                                now);

                return assetRepository
                                .save(new AssetEntity(asset, organizationId))
                                .getId();
        }
}