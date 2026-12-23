package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.asset.persistence.AssetEntity;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.comment.persistence.FindingCommentRepository;
import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingDueSoonFiltersPersistenceIntegrationTest {

        private static final UUID ORGANIZATION_A = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private static final UUID ORGANIZATION_B = UUID.fromString(
                        "00000000-0000-0000-0000-000000000502");

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer(
                        "postgres:17-alpine")
                        .withDatabaseName("securefindings_test")
                        .withUsername("securefindings_test")
                        .withPassword("securefindings_test");

        @Autowired
        private FindingDueSoonService dueSoonService;

        @Autowired
        private FindingRepository findingRepository;

        @Autowired
        private AssetRepository assetRepository;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Autowired
        private FindingAuditRepository findingAuditRepository;

        @Autowired
        private FindingCommentRepository findingCommentRepository;

        @DynamicPropertySource
        static void registerPostgresProperties(DynamicPropertyRegistry registry) {
                registry.add("spring.datasource.url", postgres::getJdbcUrl);
                registry.add("spring.datasource.username", postgres::getUsername);
                registry.add("spring.datasource.password", postgres::getPassword);
        }

        @BeforeEach
        void limpiarDatos() {
                findingAuditRepository.deleteAll();
                findingCommentRepository.deleteAll();
                findingRepository.deleteAll();
                assetRepository.deleteAll();

                jdbcTemplate.update("""
                                INSERT INTO organizations (id, name, slug, created_at)
                                VALUES (?, ?, ?, ?)
                                ON CONFLICT (id) DO NOTHING
                                """,
                                ORGANIZATION_B,
                                "Organización de prueba",
                                "organizacion-filtro-vencimientos",
                                Timestamp.from(Instant.now()));
        }

        @Test
        void deberiaFiltrarPorSeveridadActivoYOrganizacion() {
                Instant dueAt = Instant.now().plusSeconds(60 * 60);

                Asset assetA = crearActivo("API principal", "api-principal-a");
                Asset assetB = crearActivo("API secundaria", "api-secundaria-a");
                Asset assetOtherOrganization = crearActivo(
                                "API de otra organización",
                                "api-otra-organizacion");

                assetRepository.saveAllAndFlush(List.of(
                                new AssetEntity(assetA, ORGANIZATION_A),
                                new AssetEntity(assetB, ORGANIZATION_A),
                                new AssetEntity(assetOtherOrganization, ORGANIZATION_B)));

                Finding matchingFinding = Finding.create(
                                "Hallazgo coincidente",
                                "HIGH y asociado al activo A",
                                FindingSeverity.HIGH,
                                assetA.id(),
                                dueAt);

                Finding differentAsset = Finding.create(
                                "Hallazgo de otro activo",
                                "HIGH y asociado al activo B",
                                FindingSeverity.HIGH,
                                assetB.id(),
                                dueAt.plusSeconds(60));

                Finding differentSeverity = Finding.create(
                                "Hallazgo de severidad distinta",
                                "MEDIUM y asociado al activo A",
                                FindingSeverity.MEDIUM,
                                assetA.id(),
                                dueAt.plusSeconds(120));

                Finding resolvedFinding = Finding.create(
                                "Hallazgo resuelto",
                                "No debe aparecer en próximos vencimientos",
                                FindingSeverity.HIGH,
                                assetA.id(),
                                dueAt.plusSeconds(180))
                                .withStatus(FindingStatus.RESOLVED);

                Finding findingFromOtherOrganization = Finding.create(
                                "Hallazgo de otra organización",
                                "No debe cruzar el límite de organización",
                                FindingSeverity.HIGH,
                                assetOtherOrganization.id(),
                                dueAt);

                findingRepository.saveAllAndFlush(List.of(
                                new FindingEntity(matchingFinding, ORGANIZATION_A),
                                new FindingEntity(differentAsset, ORGANIZATION_A),
                                new FindingEntity(differentSeverity, ORGANIZATION_A),
                                new FindingEntity(resolvedFinding, ORGANIZATION_A),
                                new FindingEntity(findingFromOtherOrganization, ORGANIZATION_B)));

                var result = dueSoonService.findDueSoon(
                                0,
                                20,
                                7,
                                FindingSeverity.HIGH,
                                assetA.id());

                var severityResults = dueSoonService.findDueSoon(
                                0,
                                20,
                                7,
                                FindingSeverity.HIGH,
                                null);

                var assetResults = dueSoonService.findDueSoon(
                                0,
                                20,
                                7,
                                null,
                                assetA.id());

                assertEquals(1, result.getTotalElements());
                assertEquals(
                                matchingFinding.id(),
                                result.getContent().get(0).id());
                assertEquals(2, severityResults.getTotalElements());
                assertEquals(2, assetResults.getTotalElements());

                List<Finding> exportedFindings = dueSoonService.findForExport(
                                7,
                                FindingSeverity.HIGH,
                                assetA.id());

                assertEquals(1, exportedFindings.size());
                assertEquals(matchingFinding.id(), exportedFindings.get(0).id());
        }

        private Asset crearActivo(String name, String identifier) {
                return Asset.create(
                                name,
                                identifier,
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);
        }
}
