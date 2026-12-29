package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.securefindings.asset.application.AssetService;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.audit.application.AuditService;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.application.FindingBulkAssetService;
import com.securefindings.finding.application.FindingBulkDeleteService;
import com.securefindings.finding.application.FindingBulkDueDateService;
import com.securefindings.finding.application.FindingBulkSeverityService;
import com.securefindings.finding.application.FindingNotFoundException;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;

@Testcontainers
@SpringBootTest
class FindingOrganizationIsolationIntegrationTest {

        private static final UUID ORGANIZATION_A = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private static final UUID ORGANIZATION_B = UUID.fromString(
                        "00000000-0000-0000-0000-000000000002");

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
                        .withDatabaseName("securefindings_test")
                        .withUsername("securefindings_test")
                        .withPassword("securefindings_test");

        @DynamicPropertySource
        static void registerPostgresProperties(
                        DynamicPropertyRegistry registry) {

                registry.add(
                                "spring.datasource.url",
                                postgres::getJdbcUrl);

                registry.add(
                                "spring.datasource.username",
                                postgres::getUsername);

                registry.add(
                                "spring.datasource.password",
                                postgres::getPassword);
        }

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Autowired
        private FindingService findingService;

        @Autowired
        private AuditService auditService;

        @Autowired
        private FindingRepository findingRepository;

        @Autowired
        private FindingAuditRepository findingAuditRepository;

        @Autowired
        private FindingBulkDeleteService bulkDeleteService;

        @Autowired
        private FindingBulkAssetService bulkAssetService;

        @Autowired
        private FindingBulkDueDateService bulkDueDateService;

        @Autowired
        private FindingBulkSeverityService bulkSeverityService;

        @Autowired
        private AssetService assetService;

        @BeforeEach
        void prepararSegundaOrganizacion() {
                findingRepository.deleteAll();

                jdbcTemplate.update(
                                """
                                                INSERT INTO organizations (
                                                    id,
                                                    name,
                                                    slug,
                                                    created_at
                                                )
                                                VALUES (?, ?, ?, ?)
                                                ON CONFLICT (id) DO NOTHING
                                                """,
                                ORGANIZATION_B,
                                "Organización de pruebas",
                                "pruebas",
                                Timestamp.from(Instant.now()));
        }

        @AfterEach
        void limpiarContextoDeSeguridad() {
                SecurityContextHolder.clearContext();
        }

        @Test
        void unaOrganizacionNoDebeAccederAlHallazgoDeOtra() {
                autenticarEnOrganizacion(ORGANIZATION_A);

                Finding createdFinding = findingService.create(
                                "SQL Injection aislado",
                                "Hallazgo perteneciente a la organización A",
                                FindingSeverity.HIGH);

                autenticarEnOrganizacion(ORGANIZATION_B);

                assertTrue(
                                findingService
                                                .findById(createdFinding.id())
                                                .isEmpty());

                assertThrows(
                                FindingNotFoundException.class,
                                () -> findingService.deleteById(createdFinding.id()));

                autenticarEnOrganizacion(ORGANIZATION_A);

                assertTrue(
                                findingService
                                                .findById(createdFinding.id())
                                                .isPresent());
        }

        @Test
        void unaOrganizacionNoDebeAccederAlHistorialDeOtra() {
                autenticarEnOrganizacion(ORGANIZATION_A);

                Finding createdFinding = findingService.create(
                                "Auditoría aislada",
                                "El historial pertenece a la organización A",
                                FindingSeverity.HIGH);

                autenticarEnOrganizacion(ORGANIZATION_B);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> auditService.findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                20));

                autenticarEnOrganizacion(ORGANIZATION_A);

                assertEquals(
                                1,
                                auditService
                                                .findPageByFindingId(createdFinding.id(), 0, 20)
                                                .getTotalElements());
        }

        @Test
        void unaOrganizacionNoDebeConsultarAuditoriaFiltradaPorActorDeOtra() {
                autenticarEnOrganizacion(ORGANIZATION_A);

                Finding createdFinding = findingService.create(
                                "Auditoría aislada por actor",
                                "El evento pertenece a la organización A",
                                FindingSeverity.HIGH);

                auditService.register(
                                createdFinding.id(),
                                AuditAction.UPDATED,
                                "analista",
                                "audit-actor-isolation-123");

                autenticarEnOrganizacion(ORGANIZATION_B);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> auditService.findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                20,
                                                null,
                                                null,
                                                "analista"));
        }

        @Test
        void unaOrganizacionNoDebeRegistrarAuditoriaDeHallazgoDeOtra() {
                autenticarEnOrganizacion(ORGANIZATION_A);

                Finding createdFinding = findingService.create(
                                "Auditoría protegida",
                                "El evento no debe cruzar organizaciones",
                                FindingSeverity.HIGH);

                autenticarEnOrganizacion(ORGANIZATION_B);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> auditService.register(
                                                createdFinding.id(),
                                                AuditAction.UPDATED,
                                                "usuario-b"));

                autenticarEnOrganizacion(ORGANIZATION_A);

                assertEquals(
                                1,
                                auditService
                                                .findPageByFindingId(createdFinding.id(), 0, 20)
                                                .getTotalElements());
        }

        private void autenticarEnOrganizacion(UUID organizationId) {
                Jwt jwt = Jwt.withTokenValue("token-de-prueba")
                                .header("alg", "none")
                                .claim("preferred_username", "usuario-prueba")
                                .claim("organization_id", organizationId.toString())
                                .issuedAt(Instant.now().minusSeconds(60))
                                .expiresAt(Instant.now().plusSeconds(300))
                                .build();

                JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt);

                authentication.setAuthenticated(true);

                SecurityContext securityContext = SecurityContextHolder.createEmptyContext();

                securityContext.setAuthentication(authentication);

                SecurityContextHolder.setContext(securityContext);
        }

        @Test
        void unaOrganizacionNoDebeEliminarUnLoteConHallazgoDeOtra() {
                autenticarEnOrganizacion(ORGANIZATION_A);

                Finding ownFinding = findingService.create(
                                "Hallazgo propio del lote",
                                "Debe conservarse si el lote incluye un hallazgo ajeno",
                                FindingSeverity.HIGH);

                autenticarEnOrganizacion(ORGANIZATION_B);

                Finding foreignFinding = findingService.create(
                                "Hallazgo ajeno del lote",
                                "Pertenece a otra organización",
                                FindingSeverity.MEDIUM);

                autenticarEnOrganizacion(ORGANIZATION_A);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> bulkDeleteService.delete(
                                                List.of(ownFinding.id(), foreignFinding.id())));

                assertTrue(findingRepository.findByIdAndOrganizationId(
                                ownFinding.id(), ORGANIZATION_A).isPresent());
                assertTrue(findingRepository.findByIdAndOrganizationId(
                                foreignFinding.id(), ORGANIZATION_B).isPresent());
                assertTrue(findingAuditRepository.findAll().stream()
                                .filter(event -> event.getFindingId().equals(ownFinding.id())
                                                || event.getFindingId().equals(foreignFinding.id()))
                                .noneMatch(event -> event.getAction() == AuditAction.DELETED));
        }

        @Test
        void unaOrganizacionNoDebeCambiarLaFechaLimiteDeUnLoteMixto() {
                List<Finding> findings = crearHallazgosDeDosOrganizaciones();
                Finding ownFinding = findings.get(0);
                Finding foreignFinding = findings.get(1);
                Instant dueAt = Instant.parse("2030-01-15T10:00:00Z");

                assertThrows(
                                FindingNotFoundException.class,
                                () -> bulkDueDateService.updateDueDates(
                                                List.of(ownFinding.id(), foreignFinding.id()),
                                                dueAt));

                assertNull(findingRepository.findByIdAndOrganizationId(
                                ownFinding.id(), ORGANIZATION_A)
                                .orElseThrow()
                                .getDueAt());
                assertNull(findingRepository.findByIdAndOrganizationId(
                                foreignFinding.id(), ORGANIZATION_B)
                                .orElseThrow()
                                .getDueAt());
                comprobarQueNoHayAuditoria(findings, AuditAction.DUE_DATE_CHANGED);
        }

        @Test
        void unaOrganizacionNoDebeCambiarLaSeveridadDeUnLoteMixto() {
                List<Finding> findings = crearHallazgosDeDosOrganizaciones();
                Finding ownFinding = findings.get(0);
                Finding foreignFinding = findings.get(1);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> bulkSeverityService.updateSeverities(
                                                List.of(ownFinding.id(), foreignFinding.id()),
                                                FindingSeverity.CRITICAL));

                assertEquals(
                                FindingSeverity.HIGH,
                                findingRepository.findByIdAndOrganizationId(
                                                ownFinding.id(), ORGANIZATION_A)
                                                .orElseThrow()
                                                .getSeverity());
                assertEquals(
                                FindingSeverity.MEDIUM,
                                findingRepository.findByIdAndOrganizationId(
                                                foreignFinding.id(), ORGANIZATION_B)
                                                .orElseThrow()
                                                .getSeverity());
                comprobarQueNoHayAuditoria(findings, AuditAction.SEVERITY_CHANGED);
        }

        @Test
        void unaOrganizacionNoDebeCambiarElEstadoDeUnLoteMixto() {
                List<Finding> findings = crearHallazgosDeDosOrganizaciones();
                Finding ownFinding = findings.get(0);
                Finding foreignFinding = findings.get(1);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> findingService.updateStatuses(
                                                List.of(ownFinding.id(), foreignFinding.id()),
                                                FindingStatus.IN_PROGRESS));

                assertEquals(
                                FindingStatus.OPEN,
                                findingRepository.findByIdAndOrganizationId(
                                                ownFinding.id(), ORGANIZATION_A)
                                                .orElseThrow()
                                                .getStatus());
                assertEquals(
                                FindingStatus.OPEN,
                                findingRepository.findByIdAndOrganizationId(
                                                foreignFinding.id(), ORGANIZATION_B)
                                                .orElseThrow()
                                                .getStatus());
                comprobarQueNoHayAuditoria(findings, AuditAction.STATUS_CHANGED);
        }

        @Test
        void unaOrganizacionNoDebeAsociarUnActivoAUnLoteMixto() {
                List<Finding> findings = crearHallazgosDeDosOrganizaciones();
                Finding ownFinding = findings.get(0);
                Finding foreignFinding = findings.get(1);
                Asset asset = assetService.create(
                                "API aislada para pruebas",
                                "bulk-isolation-" + UUID.randomUUID(),
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                assertThrows(
                                FindingNotFoundException.class,
                                () -> bulkAssetService.updateAsset(
                                                List.of(ownFinding.id(), foreignFinding.id()),
                                                asset.id()));

                assertNull(findingRepository.findByIdAndOrganizationId(
                                ownFinding.id(), ORGANIZATION_A)
                                .orElseThrow()
                                .getAssetId());
                assertNull(findingRepository.findByIdAndOrganizationId(
                                foreignFinding.id(), ORGANIZATION_B)
                                .orElseThrow()
                                .getAssetId());
                comprobarQueNoHayAuditoria(findings, AuditAction.ASSET_LINK_CHANGED);
        }

        private List<Finding> crearHallazgosDeDosOrganizaciones() {
                autenticarEnOrganizacion(ORGANIZATION_A);

                Finding ownFinding = findingService.create(
                                "Hallazgo propio del lote",
                                "Pertenece a la organización A",
                                FindingSeverity.HIGH);

                autenticarEnOrganizacion(ORGANIZATION_B);

                Finding foreignFinding = findingService.create(
                                "Hallazgo ajeno del lote",
                                "Pertenece a la organización B",
                                FindingSeverity.MEDIUM);

                autenticarEnOrganizacion(ORGANIZATION_A);
                return List.of(ownFinding, foreignFinding);
        }

        private void comprobarQueNoHayAuditoria(
                        List<Finding> findings,
                        AuditAction action) {
                assertTrue(findingAuditRepository.findAll().stream()
                                .noneMatch(event -> event.getAction() == action
                                                && findings.stream()
                                                                .anyMatch(finding -> finding.id()
                                                                                .equals(event.getFindingId()))));
        }
}
