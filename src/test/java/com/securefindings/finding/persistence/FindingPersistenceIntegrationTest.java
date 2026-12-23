package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
import com.securefindings.audit.persistence.FindingAuditEntity;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.api.FindingSortDirection;
import com.securefindings.finding.api.FindingSortField;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.application.FindingStatusTransitionException;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingOverdueSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.finding.domain.FindingTrend;
import com.securefindings.finding.domain.FindingTrendInterval;
import com.securefindings.security.RequestCorrelationFilter;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingPersistenceIntegrationTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        @Autowired
        private AuditService auditService;

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer(
                        "postgres:17-alpine")
                        .withDatabaseName("securefindings_test")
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
        private FindingService findingService;

        @Autowired
        private FindingRepository findingRepository;

        @Autowired
        private FindingAuditRepository findingAuditRepository;

        @Autowired
        private AssetService assetService;

        @BeforeEach
        void limpiarBaseDeDatos() {
                findingAuditRepository.deleteAll();
                findingRepository.deleteAll();
        }

        @Test
        void deberiaPersistirYRecuperarUnHallazgoEnPostgreSQL() {
                Finding createdFinding = findingService.create(
                                "SQL Injection de integración",
                                "Hallazgo persistido en PostgreSQL",
                                FindingSeverity.HIGH);

                Finding recoveredFinding = findingService
                                .findById(createdFinding.id())
                                .orElseThrow();

                assertEquals(createdFinding.id(), recoveredFinding.id());
                assertEquals(createdFinding.title(), recoveredFinding.title());
                assertEquals(createdFinding.description(), recoveredFinding.description());
                assertEquals(FindingSeverity.HIGH, recoveredFinding.severity());
                assertEquals(FindingStatus.OPEN, recoveredFinding.status());
        }

        @Test
        void deberiaActualizarElEstadoDeUnHallazgoPersistido() {
                Finding createdFinding = findingService.create(
                                "Cross-Site Scripting",
                                "Contenido sin escapar",
                                FindingSeverity.MEDIUM);

                Finding updatedFinding = findingService.updateStatus(
                                createdFinding.id(),
                                FindingStatus.IN_PROGRESS);

                assertEquals(FindingStatus.IN_PROGRESS, updatedFinding.status());

                Finding recoveredFinding = findingService
                                .findById(createdFinding.id())
                                .orElseThrow();

                assertEquals(FindingStatus.IN_PROGRESS, recoveredFinding.status());
        }

        @Test
        void deberiaListarLosHallazgosPersistidos() {
                Finding firstFinding = findingService.create(
                                "SQL Injection",
                                "Consulta sin parametrizar",
                                FindingSeverity.CRITICAL);

                Finding secondFinding = findingService.create(
                                "Cross-Site Scripting",
                                "Salida sin escapar",
                                FindingSeverity.HIGH);

                Page<Finding> findingPage = findingService.findPage(0, 20, null, null);
                List<Finding> findings = findingPage.getContent();

                assertEquals(2, findingPage.getTotalElements());

                assertEquals(2, findings.size());
                assertTrue(findings.stream()
                                .anyMatch(finding -> finding.id().equals(firstFinding.id())));
                assertTrue(findings.stream()
                                .anyMatch(finding -> finding.id().equals(secondFinding.id())));
        }

        @Test
        void deberiaEliminarUnHallazgoPersistido() {
                Finding createdFinding = findingService.create(
                                "Configuración insegura",
                                "Credenciales expuestas",
                                FindingSeverity.HIGH);

                findingService.deleteById(createdFinding.id());

                assertTrue(findingService
                                .findById(createdFinding.id())
                                .isEmpty());
        }

        @Test
        void deberiaPersistirLaAuditoriaDeLasOperaciones() {
                Finding createdFinding = findingService.create(
                                "SQL Injection auditado",
                                "Hallazgo para comprobar auditoría",
                                FindingSeverity.HIGH);

                findingService.updateStatus(
                                createdFinding.id(),
                                FindingStatus.IN_PROGRESS);

                findingService.deleteById(createdFinding.id());

                List<FindingAuditEntity> auditEvents = findingAuditRepository
                                .findByFindingIdAndOrganizationIdOrderByOccurredAtAsc(
                                                createdFinding.id(),
                                                ORGANIZATION_ID,
                                                PageRequest.of(0, 20))
                                .getContent();

                assertEquals(3, auditEvents.size());

                assertEquals(
                                List.of(
                                                AuditAction.CREATED,
                                                AuditAction.STATUS_CHANGED,
                                                AuditAction.DELETED),
                                auditEvents.stream()
                                                .map(event -> Objects.requireNonNull(
                                                                event,
                                                                "El repositorio devolvió un evento de auditoría nulo")
                                                                .getAction())
                                                .toList());

                FindingAuditEntity statusEvent = Objects.requireNonNull(
                                auditEvents.get(1),
                                "El evento de cambio de estado no puede ser nulo");

                assertEquals(FindingStatus.OPEN, statusEvent.getPreviousStatus());
                assertEquals(FindingStatus.IN_PROGRESS, statusEvent.getNewStatus());
        }

        @Test
        void deberiaBuscarHallazgosPersistidosPorTituloYDescripcion() {
                Finding titleMatch = findingService.create(
                                "SQL Injection",
                                "Consulta sin parametrizar",
                                FindingSeverity.HIGH);

                Finding descriptionMatch = findingService.create(
                                "Configuración insegura",
                                "El hallazgo contiene referencias a SQL",
                                FindingSeverity.MEDIUM);

                var results = findingService.findPage(
                                0,
                                20,
                                " SQL ",
                                null,
                                null);

                assertEquals(2, results.getTotalElements());

                assertTrue(results.getContent()
                                .stream()
                                .anyMatch(finding -> finding.id()
                                                .equals(titleMatch.id())));

                assertTrue(results.getContent()
                                .stream()
                                .anyMatch(finding -> finding.id()
                                                .equals(descriptionMatch.id())));
        }

        @Test
        void deberiaPaginarLaAuditoriaPersistidaEnPostgreSQL() {
                Finding createdFinding = findingService.create(
                                "SQL Injection",
                                "Consulta sin parametrizar",
                                FindingSeverity.HIGH);

                findingService.updateStatus(
                                createdFinding.id(),
                                FindingStatus.IN_PROGRESS);

                Page<FindingAuditEntity> firstPage = auditService
                                .findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                1);

                Page<FindingAuditEntity> secondPage = auditService
                                .findPageByFindingId(
                                                createdFinding.id(),
                                                1,
                                                1);

                assertEquals(1, firstPage.getContent().size());
                assertEquals(2, firstPage.getTotalElements());
                assertEquals(2, firstPage.getTotalPages());
                assertEquals(0, firstPage.getNumber());
                assertEquals(1, firstPage.getSize());
                assertEquals(AuditAction.CREATED,
                                firstPage.getContent().get(0).getAction());
                assertEquals("system",
                                firstPage.getContent().get(0).getActor());
                assertEquals(true, firstPage.isFirst());
                assertEquals(false, firstPage.isLast());

                FindingAuditEntity statusEvent = secondPage.getContent().get(0);

                assertEquals(
                                AuditAction.STATUS_CHANGED,
                                statusEvent.getAction());
                assertEquals(FindingStatus.OPEN, statusEvent.getPreviousStatus());
                assertEquals(FindingStatus.IN_PROGRESS, statusEvent.getNewStatus());
        }

        @Test
        void deberiaOrdenarLosHallazgosPorTituloEnPostgreSQL() {

                findingRepository.save(
                                new FindingEntity(
                                                Finding.create(
                                                                "Zeta",
                                                                "Descripción Z",
                                                                FindingSeverity.MEDIUM),
                                                ORGANIZATION_ID));

                findingRepository.save(
                                new FindingEntity(
                                                Finding.create(
                                                                "Alpha",
                                                                "Descripción A",
                                                                FindingSeverity.MEDIUM),
                                                ORGANIZATION_ID));

                Page<FindingEntity> result = findingRepository.findPageByFilters(
                                ORGANIZATION_ID,
                                null,
                                null,
                                null,
                                null,
                                null,
                                PageRequest.of(
                                                0,
                                                20,
                                                Sort.by(
                                                                Sort.Order.asc("title"),
                                                                Sort.Order.asc("id"))));

                assertEquals(2, result.getTotalElements());
                assertEquals(
                                "Alpha",
                                result.getContent().get(0).getTitle());
                assertEquals(
                                "Zeta",
                                result.getContent().get(1).getTitle());
        }

        @Test
        void deberiaPersistirElRequestIdEnLaAuditoria() {
                Finding createdFinding;

                MDC.put(
                                RequestCorrelationFilter.MDC_KEY,
                                "integration-request-123");

                try {
                        createdFinding = findingService.create(
                                        "Hallazgo trazable",
                                        "Auditoría con identificador de petición",
                                        FindingSeverity.HIGH);
                } finally {
                        MDC.remove(RequestCorrelationFilter.MDC_KEY);
                }

                List<FindingAuditEntity> auditEvents = findingAuditRepository
                                .findByFindingIdAndOrganizationIdOrderByOccurredAtAsc(
                                                createdFinding.id(),
                                                ORGANIZATION_ID,
                                                PageRequest.of(0, 20))
                                .getContent();

                assertEquals(1, auditEvents.size());
                assertEquals(
                                "integration-request-123",
                                auditEvents.get(0).getRequestId());
        }

        @Test
        void deberiaFiltrarLaAuditoriaPersistidaPorAccionYRequestId() {
                Finding createdFinding;

                MDC.put(
                                RequestCorrelationFilter.MDC_KEY,
                                "audit-created-123");

                try {
                        createdFinding = findingService.create(
                                        "Hallazgo filtrable",
                                        "Auditoría con filtros",
                                        FindingSeverity.HIGH);

                        MDC.put(
                                        RequestCorrelationFilter.MDC_KEY,
                                        "audit-updated-456");

                        findingService.updateStatus(
                                        createdFinding.id(),
                                        FindingStatus.IN_PROGRESS);
                } finally {
                        MDC.remove(RequestCorrelationFilter.MDC_KEY);
                }

                Page<FindingAuditEntity> createdEvents = auditService
                                .findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                20,
                                                AuditAction.CREATED,
                                                null);

                Page<FindingAuditEntity> requestEvents = auditService
                                .findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                20,
                                                null,
                                                "audit-updated-456");

                Page<FindingAuditEntity> combinedEvents = auditService
                                .findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                20,
                                                AuditAction.STATUS_CHANGED,
                                                "audit-updated-456");

                assertEquals(1, createdEvents.getTotalElements());
                assertEquals(
                                AuditAction.CREATED,
                                createdEvents.getContent().get(0).getAction());

                assertEquals(1, requestEvents.getTotalElements());
                assertEquals(
                                "audit-updated-456",
                                requestEvents.getContent().get(0).getRequestId());

                assertEquals(1, combinedEvents.getTotalElements());
                assertEquals(
                                AuditAction.STATUS_CHANGED,
                                combinedEvents.getContent().get(0).getAction());
        }

        @Test
        void deberiaFiltrarLaAuditoriaPersistidaPorActorEnPostgreSQL() {
                Finding finding = findingService.create(
                                "Hallazgo para filtrar auditoría",
                                "Prueba de búsqueda por actor",
                                FindingSeverity.MEDIUM);

                auditService.register(
                                finding.id(),
                                AuditAction.UPDATED,
                                "analista",
                                "actor-request-1");

                auditService.register(
                                finding.id(),
                                AuditAction.UPDATED,
                                "administrador",
                                "actor-request-2");

                Page<FindingAuditEntity> result = auditService.findPageByFindingId(
                                finding.id(),
                                0,
                                20,
                                AuditAction.UPDATED,
                                "actor-request-1",
                                "analista");

                assertEquals(1, result.getTotalElements());
                assertEquals("analista", result.getContent().get(0).getActor());
                assertEquals(
                                "actor-request-1",
                                result.getContent().get(0).getRequestId());
        }

        @Test
        void deberiaFiltrarLaAuditoriaPersistidaPorActor() {
                Finding createdFinding = findingService.create(
                                "Auditoría filtrada por actor",
                                "Hallazgo para probar el filtro de auditoría",
                                FindingSeverity.HIGH);

                auditService.register(
                                createdFinding.id(),
                                AuditAction.UPDATED,
                                "analista",
                                "actor-filter-request-1");

                auditService.register(
                                createdFinding.id(),
                                AuditAction.UPDATED,
                                "administrador",
                                "actor-filter-request-2");

                Page<FindingAuditEntity> analystEvents = auditService
                                .findPageByFindingId(
                                                createdFinding.id(),
                                                0,
                                                20,
                                                null,
                                                null,
                                                "analista");

                assertEquals(1, analystEvents.getTotalElements());
                assertEquals(
                                "analista",
                                analystEvents.getContent().get(0).getActor());
                assertEquals(
                                "actor-filter-request-1",
                                analystEvents.getContent().get(0).getRequestId());
        }

        @Test
        void deberiaFiltrarLosHallazgosPorUnRangoInclusivoDeFechaDeCreacion() {
                Instant createdFrom = Instant.parse("2026-10-01T10:00:00Z");
                Instant createdTo = Instant.parse("2026-10-03T10:00:00Z");

                Finding beforeRange = saveFindingAt(
                                "Antes del rango",
                                Instant.parse("2026-10-01T09:59:59Z"));
                Finding fromBoundary = saveFindingAt(
                                "Inicio del rango",
                                createdFrom);
                Finding withinRange = saveFindingAt(
                                "Dentro del rango",
                                Instant.parse("2026-10-02T10:00:00Z"));
                Finding toBoundary = saveFindingAt(
                                "Fin del rango",
                                createdTo);

                Page<Finding> results = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.ASC,
                                createdFrom,
                                createdTo);

                assertEquals(3, results.getTotalElements());
                assertTrue(results.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(fromBoundary.id())));
                assertTrue(results.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(withinRange.id())));
                assertTrue(results.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(toBoundary.id())));
                assertTrue(results.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(beforeRange.id())));
        }

        @Test
        void deberiaFiltrarLosHallazgosPorUnRangoInclusivoDeFechaLimite() {
                Instant dueAtFrom = Instant.parse("2026-10-01T10:00:00Z");
                Instant dueAtTo = Instant.parse("2026-10-03T10:00:00Z");

                Finding beforeRange = saveFindingWithDueAt(
                                "Vencimiento anterior",
                                Instant.parse("2026-10-01T09:59:59Z"));
                Finding fromBoundary = saveFindingWithDueAt(
                                "Vencimiento al inicio",
                                dueAtFrom);
                Finding withinRange = saveFindingWithDueAt(
                                "Vencimiento dentro del rango",
                                Instant.parse("2026-10-02T10:00:00Z"));
                Finding toBoundary = saveFindingWithDueAt(
                                "Vencimiento al final",
                                dueAtTo);
                Finding afterRange = saveFindingWithDueAt(
                                "Vencimiento posterior",
                                Instant.parse("2026-10-03T10:00:01Z"));
                Finding withoutDueAt = saveFindingWithDueAt(
                                "Sin fecha límite",
                                null);

                Page<Finding> results = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.ASC,
                                null,
                                null,
                                null,
                                dueAtFrom,
                                dueAtTo);

                assertEquals(3, results.getTotalElements());
                assertTrue(results.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(fromBoundary.id())));
                assertTrue(results.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(withinRange.id())));
                assertTrue(results.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(toBoundary.id())));
                assertTrue(results.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(beforeRange.id())));
                assertTrue(results.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(afterRange.id())));
                assertTrue(results.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(withoutDueAt.id())));

                Page<Finding> resultsFrom = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.ASC,
                                null,
                                null,
                                null,
                                dueAtFrom,
                                null);
                assertEquals(4, resultsFrom.getTotalElements());
                assertTrue(resultsFrom.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(afterRange.id())));
                assertTrue(resultsFrom.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(beforeRange.id())));
                assertTrue(resultsFrom.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(withoutDueAt.id())));

                Page<Finding> resultsTo = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.ASC,
                                null,
                                null,
                                null,
                                null,
                                dueAtTo);
                assertEquals(4, resultsTo.getTotalElements());
                assertTrue(resultsTo.getContent().stream()
                                .anyMatch(finding -> finding.id().equals(beforeRange.id())));
                assertTrue(resultsTo.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(afterRange.id())));
                assertTrue(resultsTo.getContent().stream()
                                .noneMatch(finding -> finding.id().equals(withoutDueAt.id())));
        }

        @Test
        void deberiaOrdenarPorFechaLimiteYDejarAlFinalLosHallazgosSinFecha() {
                Instant earlierDueAt = Instant.parse("2026-10-01T10:00:00Z");
                Instant laterDueAt = Instant.parse("2026-10-02T10:00:00Z");

                Finding later = saveFindingWithDueAt("Vence después", laterDueAt);
                Finding earlier = saveFindingWithDueAt("Vence antes", earlierDueAt);
                Finding withoutDueAt = saveFindingWithDueAt("Sin vencimiento", null);

                Page<Finding> ascending = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.ASC);
                assertEquals(3, ascending.getContent().size());
                assertEquals(earlier.id(), ascending.getContent().get(0).id());
                assertEquals(later.id(), ascending.getContent().get(1).id());
                assertEquals(withoutDueAt.id(), ascending.getContent().get(2).id());

                Page<Finding> descending = findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.DESC);
                assertEquals(3, descending.getContent().size());
                assertEquals(later.id(), descending.getContent().get(0).id());
                assertEquals(earlier.id(), descending.getContent().get(1).id());
                assertEquals(withoutDueAt.id(), descending.getContent().get(2).id());

                List<Finding> exported = findingService.findForExport(
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.ASC);
                assertEquals(3, exported.size());
                assertEquals(earlier.id(), exported.get(0).id());
                assertEquals(later.id(), exported.get(1).id());
                assertEquals(withoutDueAt.id(), exported.get(2).id());
        }

        private Finding saveFindingWithDueAt(
                        String title,
                        Instant dueAt) {

                Finding finding = Finding.create(
                                title,
                                "Prueba del filtro por fecha límite",
                                FindingSeverity.HIGH,
                                null,
                                dueAt);

                findingRepository.saveAndFlush(new FindingEntity(finding, ORGANIZATION_ID));
                return finding;
        }

        private Finding saveFindingAt(
                        String title,
                        Instant createdAt) {

                Finding finding = new Finding(
                                UUID.randomUUID(),
                                title,
                                "Prueba del filtro por fecha de creación",
                                FindingSeverity.HIGH,
                                FindingStatus.OPEN,
                                createdAt,
                                createdAt);

                findingRepository.save(new FindingEntity(finding, ORGANIZATION_ID));
                return finding;
        }

        @Test
        void deberiaAgruparElResumenPersistidoPorEstadoYSeveridad() {
                Finding inProgress = findingService.create(
                                "Hallazgo en progreso",
                                "Prueba de resumen",
                                FindingSeverity.HIGH);
                findingService.updateStatus(
                                inProgress.id(),
                                FindingStatus.IN_PROGRESS);

                Finding resolved = findingService.create(
                                "Hallazgo resuelto",
                                "Prueba de resumen",
                                FindingSeverity.MEDIUM);
                findingService.updateStatus(
                                resolved.id(),
                                FindingStatus.RESOLVED);

                findingService.create(
                                "Hallazgo abierto",
                                "Prueba de resumen",
                                FindingSeverity.CRITICAL);

                Finding falsePositive = findingService.create(
                                "Falso positivo",
                                "Prueba de resumen",
                                FindingSeverity.LOW);
                findingService.updateStatus(
                                falsePositive.id(),
                                FindingStatus.FALSE_POSITIVE);

                FindingSummary summary = findingService.getSummary();

                assertEquals(4L, summary.total());
                assertEquals(1L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(1L, summary.byStatus().get(FindingStatus.IN_PROGRESS));
                assertEquals(1L, summary.byStatus().get(FindingStatus.RESOLVED));
                assertEquals(1L, summary.byStatus().get(FindingStatus.FALSE_POSITIVE));

                assertEquals(1L, summary.bySeverity().get(FindingSeverity.LOW));
                assertEquals(1L, summary.bySeverity().get(FindingSeverity.MEDIUM));
                assertEquals(1L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(1L, summary.bySeverity().get(FindingSeverity.CRITICAL));
        }

        @Test
        void deberiaFiltrarElResumenPorIntervaloInclusivoDeCreacion() {
                Instant createdFrom = Instant.parse("2000-01-02T00:00:00Z");
                Instant createdTo = Instant.parse("2000-01-04T00:00:00Z");

                saveFindingAt(
                                "Antes del intervalo",
                                Instant.parse("2000-01-01T23:59:59Z"));
                saveFindingAt("Inicio del intervalo", createdFrom);
                saveFindingAt(
                                "Dentro del intervalo",
                                Instant.parse("2000-01-03T00:00:00Z"));
                saveFindingAt("Fin del intervalo", createdTo);
                saveFindingAt(
                                "Después del intervalo",
                                Instant.parse("2000-01-04T00:00:01Z"));

                FindingSummary summary = findingService.getSummary(
                                createdFrom,
                                createdTo);

                assertEquals(3L, summary.total());
                assertEquals(3L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(3L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.LOW));
        }

        @Test
        void deberiaFiltrarLaAuditoriaPersistidaPorRangoDeFechasInclusive() {
                Finding finding = findingService.create(
                                "Hallazgo con auditoría filtrada por fecha",
                                "Prueba de límites temporales inclusivos",
                                FindingSeverity.HIGH);

                Instant diaAnterior = Instant.parse("2020-01-01T00:00:00Z");
                Instant desde = Instant.parse("2020-01-02T00:00:00Z");
                Instant hasta = Instant.parse("2020-01-03T00:00:00Z");
                Instant diaPosterior = Instant.parse("2020-01-04T00:00:00Z");

                findingAuditRepository.saveAll(List.of(
                                new FindingAuditEntity(
                                                UUID.randomUUID(),
                                                finding.id(),
                                                ORGANIZATION_ID,
                                                AuditAction.UPDATED,
                                                "analista",
                                                diaAnterior),
                                new FindingAuditEntity(
                                                UUID.randomUUID(),
                                                finding.id(),
                                                ORGANIZATION_ID,
                                                AuditAction.UPDATED,
                                                "analista",
                                                desde),
                                new FindingAuditEntity(
                                                UUID.randomUUID(),
                                                finding.id(),
                                                ORGANIZATION_ID,
                                                AuditAction.UPDATED,
                                                "analista",
                                                hasta),
                                new FindingAuditEntity(
                                                UUID.randomUUID(),
                                                finding.id(),
                                                ORGANIZATION_ID,
                                                AuditAction.UPDATED,
                                                "analista",
                                                diaPosterior)));

                Page<FindingAuditEntity> result = auditService.findPageByFindingId(
                                finding.id(),
                                0,
                                20,
                                null,
                                null,
                                null,
                                desde,
                                hasta);

                assertEquals(2, result.getTotalElements());
                assertEquals(
                                List.of(desde, hasta),
                                result.getContent().stream()
                                                .map(event -> Objects.requireNonNull(
                                                                event,
                                                                "El repositorio devolvió un evento nulo")
                                                                .getOccurredAt())
                                                .toList());
        }

        @Test
        void deberiaFiltrarElResumenPersistidoPorActivo() {
                Asset firstAsset = assetService.create(
                                "Activo de resumen A",
                                "https://summary-" + UUID.randomUUID() + ".example.test",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                Asset secondAsset = assetService.create(
                                "Activo de resumen B",
                                "https://summary-" + UUID.randomUUID() + ".example.test",
                                AssetType.API,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.HIGH);

                Finding inProgressFinding = findingService.create(
                                "Hallazgo en curso del activo A",
                                "Descripción del hallazgo",
                                FindingSeverity.HIGH,
                                firstAsset.id());

                findingService.updateStatus(
                                inProgressFinding.id(),
                                FindingStatus.IN_PROGRESS);

                findingService.create(
                                "Hallazgo abierto del activo A",
                                "Otro hallazgo del activo",
                                FindingSeverity.MEDIUM,
                                firstAsset.id());

                findingService.create(
                                "Hallazgo de otro activo",
                                "No debe aparecer en el resumen",
                                FindingSeverity.CRITICAL,
                                secondAsset.id());

                FindingSummary summary = findingService.getSummary(
                                null,
                                null,
                                firstAsset.id());

                assertEquals(2L, summary.total());
                assertEquals(1L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(1L, summary.byStatus().get(FindingStatus.IN_PROGRESS));
                assertEquals(0L, summary.byStatus().get(FindingStatus.RESOLVED));

                assertEquals(1L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(1L, summary.bySeverity().get(FindingSeverity.MEDIUM));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.CRITICAL));
        }

        @Test
        void deberiaPersistirYRecuperarLaFechaLimiteDeUnHallazgo() {
                Instant dueAt = Instant.parse("2026-12-01T09:00:00Z");

                Finding finding = Finding.create(
                                "Hallazgo con fecha límite",
                                "Descripción de prueba",
                                FindingSeverity.HIGH,
                                null,
                                dueAt);

                FindingEntity savedEntity = findingRepository.saveAndFlush(
                                new FindingEntity(finding, ORGANIZATION_ID));

                FindingEntity recoveredEntity = findingRepository
                                .findByIdAndOrganizationId(
                                                savedEntity.getId(),
                                                ORGANIZATION_ID)
                                .orElseThrow();

                assertEquals(dueAt, recoveredEntity.toDomain().dueAt());
        }

        @Test
        void deberiaListarSoloHallazgosVencidosQueSiguenAbiertos() {
                Instant firstDueAt = Instant.parse("2020-01-01T00:00:00Z");
                Instant secondDueAt = Instant.parse("2020-01-02T00:00:00Z");
                Instant futureDueAt = Instant.parse("2099-01-01T00:00:00Z");

                Finding openOverdue = findingService.create(
                                "SQL Injection vencido",
                                "Hallazgo abierto con fecha pasada",
                                FindingSeverity.HIGH,
                                null,
                                firstDueAt);

                Finding inProgressOverdue = findingService.create(
                                "XSS vencido",
                                "Hallazgo en curso con fecha pasada",
                                FindingSeverity.MEDIUM,
                                null,
                                secondDueAt);

                Finding resolvedOverdue = findingService.create(
                                "Hallazgo resuelto",
                                "Hallazgo resuelto con fecha pasada",
                                FindingSeverity.LOW,
                                null,
                                firstDueAt);

                findingService.updateStatus(
                                resolvedOverdue.id(),
                                FindingStatus.RESOLVED);

                findingService.create(
                                "Hallazgo con fecha futura",
                                "Todavía no está vencido",
                                FindingSeverity.HIGH,
                                null,
                                futureDueAt);

                findingService.create(
                                "Hallazgo sin fecha límite",
                                "No tiene fecha límite asignada",
                                FindingSeverity.LOW);

                Page<Finding> overduePage = findingService.findOverduePage(0, 20);

                assertEquals(2L, overduePage.getTotalElements());
                assertEquals(
                                openOverdue.id(),
                                overduePage.getContent().get(0).id());
                assertEquals(
                                inProgressOverdue.id(),
                                overduePage.getContent().get(1).id());
        }

        @Test
        void deberiaResumirHallazgosVencidosPorEstadoYSeveridad() {
                Instant firstDueAt = Instant.parse("2020-01-01T00:00:00Z");
                Instant secondDueAt = Instant.parse("2020-01-02T00:00:00Z");
                Instant futureDueAt = Instant.parse("2099-01-01T00:00:00Z");

                findingService.create(
                                "Hallazgo abierto vencido",
                                "Hallazgo de severidad alta",
                                FindingSeverity.HIGH,
                                null,
                                firstDueAt);

                Finding inProgressOverdue = findingService.create(
                                "Hallazgo en curso vencido",
                                "Hallazgo de severidad media",
                                FindingSeverity.MEDIUM,
                                null,
                                secondDueAt);

                findingService.updateStatus(
                                inProgressOverdue.id(),
                                FindingStatus.IN_PROGRESS);

                Finding resolvedOverdue = findingService.create(
                                "Hallazgo resuelto vencido",
                                "No debe aparecer en el resumen",
                                FindingSeverity.CRITICAL,
                                null,
                                firstDueAt);

                findingService.updateStatus(
                                resolvedOverdue.id(),
                                FindingStatus.RESOLVED);

                findingService.create(
                                "Hallazgo futuro",
                                "Todavía no está vencido",
                                FindingSeverity.CRITICAL,
                                null,
                                futureDueAt);

                findingService.create(
                                "Hallazgo sin fecha límite",
                                "No debe aparecer en el resumen",
                                FindingSeverity.LOW);

                FindingOverdueSummary summary = findingService.getOverdueSummary();

                assertEquals(2L, summary.total());
                assertEquals(1L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(1L, summary.byStatus().get(FindingStatus.IN_PROGRESS));
                assertEquals(0L, summary.byStatus().get(FindingStatus.RESOLVED));

                assertEquals(1L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(1L, summary.bySeverity().get(FindingSeverity.MEDIUM));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.CRITICAL));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.LOW));
        }

        private void saveTrendFinding(
                        String title,
                        Instant createdAt,
                        FindingSeverity severity) {

                Finding finding = new Finding(
                                UUID.randomUUID(),
                                title,
                                "Hallazgo de prueba para la tendencia temporal",
                                severity,
                                FindingStatus.OPEN,
                                createdAt,
                                createdAt);

                findingRepository.saveAndFlush(
                                new FindingEntity(finding, ORGANIZATION_ID));
        }

        @Test
        void deberiaConsultarLaTendenciaEnPostgreSQLYCompletarDiasVacios() {
                Instant from = Instant.parse("2026-01-01T12:00:00Z");
                Instant to = Instant.parse("2026-01-04T00:00:00Z");

                saveTrendFinding(
                                "Antes del inicio",
                                Instant.parse("2026-01-01T11:59:59Z"),
                                FindingSeverity.CRITICAL);
                saveTrendFinding(
                                "Hallazgo alto",
                                from,
                                FindingSeverity.HIGH);
                saveTrendFinding(
                                "Hallazgo bajo",
                                Instant.parse("2026-01-01T15:00:00Z"),
                                FindingSeverity.LOW);
                saveTrendFinding(
                                "Hallazgo crítico",
                                Instant.parse("2026-01-03T23:59:59Z"),
                                FindingSeverity.CRITICAL);
                saveTrendFinding(
                                "En el límite final exclusivo",
                                to,
                                FindingSeverity.MEDIUM);

                FindingTrend trend = findingService.getTrend(
                                from,
                                to,
                                FindingTrendInterval.DAY,
                                null);

                assertEquals(3, trend.points().size());

                long total = 0L;

                for (FindingTrend.Point point : trend.points()) {
                        total += point.total();
                }

                assertEquals(3L, total);

                assertEquals(2L, trend.points().get(0).total());
                assertEquals(
                                1L,
                                trend.points().get(0).bySeverity().get(FindingSeverity.HIGH));
                assertEquals(
                                1L,
                                trend.points().get(0).bySeverity().get(FindingSeverity.LOW));

                assertEquals(0L, trend.points().get(1).total());

                assertEquals(1L, trend.points().get(2).total());
                assertEquals(
                                1L,
                                trend.points().get(2).bySeverity().get(FindingSeverity.CRITICAL));
        }

        @Test
        void deberiaActualizarVariosHallazgosYRegistrarCadaEvento() {
                Finding first = findingService.create(
                                "Hallazgo masivo 1",
                                "Descripción del primer hallazgo",
                                FindingSeverity.HIGH);

                Finding second = findingService.create(
                                "Hallazgo masivo 2",
                                "Descripción del segundo hallazgo",
                                FindingSeverity.MEDIUM);

                List<Finding> updated = findingService.updateStatuses(
                                List.of(first.id(), second.id()),
                                FindingStatus.IN_PROGRESS);

                assertEquals(2, updated.size());
                assertEquals(
                                first.id(),
                                Objects.requireNonNull(updated.get(0)).id());
                assertEquals(
                                second.id(),
                                Objects.requireNonNull(updated.get(1)).id());

                for (UUID findingId : List.of(first.id(), second.id())) {
                        Page<FindingAuditEntity> events = findingAuditRepository
                                        .findByFindingIdAndOrganizationIdOrderByOccurredAtAsc(
                                                        findingId,
                                                        ORGANIZATION_ID,
                                                        PageRequest.of(0, 10));

                        FindingAuditEntity statusEvent = events.getContent().get(1);

                        assertEquals(
                                        AuditAction.STATUS_CHANGED,
                                        statusEvent.getAction());
                        assertEquals(FindingStatus.OPEN, statusEvent.getPreviousStatus());
                        assertEquals(FindingStatus.IN_PROGRESS, statusEvent.getNewStatus());
                }
        }

        @Test
        void deberiaMantenerElLoteSinCambiosSiUnaTransicionNoEsValida() {
                Finding open = findingService.create(
                                "Hallazgo que debe quedar abierto",
                                "Descripción del hallazgo abierto",
                                FindingSeverity.HIGH);

                Finding resolved = findingService.create(
                                "Hallazgo resuelto",
                                "Descripción del hallazgo resuelto",
                                FindingSeverity.MEDIUM);

                findingService.updateStatus(
                                resolved.id(),
                                FindingStatus.RESOLVED);

                assertThrows(
                                FindingStatusTransitionException.class,
                                () -> findingService.updateStatuses(
                                                List.of(open.id(), resolved.id()),
                                                FindingStatus.FALSE_POSITIVE));

                assertEquals(
                                FindingStatus.OPEN,
                                findingService.getById(open.id()).status());

                Page<FindingAuditEntity> openEvents = findingAuditRepository
                                .findByFindingIdAndOrganizationIdOrderByOccurredAtAsc(
                                                open.id(),
                                                ORGANIZATION_ID,
                                                PageRequest.of(0, 10));

                assertEquals(1, openEvents.getTotalElements());
                assertEquals(
                                AuditAction.CREATED,
                                openEvents.getContent().get(0).getAction());
        }

        @Test
        void deberiaPersistirElMotivoDeLaTransicionEnPostgreSQL() {
                Finding createdFinding = findingService.create(
                                "Hallazgo con motivo de transición",
                                "Prueba de persistencia del motivo de auditoría",
                                FindingSeverity.HIGH);
                String reason = "Confirmado mediante una prueba de explotación controlada";

                findingService.updateStatus(
                                createdFinding.id(),
                                FindingStatus.IN_PROGRESS,
                                reason);

                Page<FindingAuditEntity> events = findingAuditRepository
                                .findByFindingIdAndOrganizationIdAndActionOrderByOccurredAtAsc(
                                                createdFinding.id(),
                                                ORGANIZATION_ID,
                                                AuditAction.STATUS_CHANGED,
                                                PageRequest.of(0, 10));

                assertEquals(1, events.getTotalElements());
                assertEquals(reason, events.getContent().get(0).getReason());
        }

}
