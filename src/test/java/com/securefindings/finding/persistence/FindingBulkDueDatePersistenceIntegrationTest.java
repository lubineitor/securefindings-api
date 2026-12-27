package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.HashSet;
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

import com.securefindings.audit.domain.AuditAction;
import com.securefindings.audit.persistence.FindingAuditEntity;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.application.FindingBulkDueDateService;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingBulkDueDatePersistenceIntegrationTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private static final Instant TARGET_DUE_AT = Instant.parse(
                        "2026-12-20T10:00:00Z");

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
        private FindingRepository findingRepository;

        @Autowired
        private FindingAuditRepository findingAuditRepository;

        @Autowired
        private FindingService findingService;

        @Autowired
        private FindingBulkDueDateService bulkDueDateService;

        @BeforeEach
        void limpiarBaseDeDatos() {
                findingAuditRepository.deleteAll();
                findingRepository.deleteAll();
        }

        @Test
        void deberiaActualizarYAuditarTodasLasFechasEnPostgreSQL() {
                Finding first = findingService.create(
                                "Primer hallazgo de integración",
                                "Descripción del primer hallazgo",
                                FindingSeverity.HIGH);

                Finding second = findingService.create(
                                "Segundo hallazgo de integración",
                                "Descripción del segundo hallazgo",
                                FindingSeverity.MEDIUM);

                findingAuditRepository.deleteAll();

                List<Finding> updatedFindings = bulkDueDateService.updateDueDates(
                                List.of(first.id(), second.id()),
                                TARGET_DUE_AT);

                assertEquals(2, updatedFindings.size());
                assertEquals(first.id(), updatedFindings.get(0).id());
                assertEquals(second.id(), updatedFindings.get(1).id());
                assertEquals(TARGET_DUE_AT, updatedFindings.get(0).dueAt());
                assertEquals(TARGET_DUE_AT, updatedFindings.get(1).dueAt());

                FindingEntity persistedFirst = findingRepository
                                .findByIdAndOrganizationId(first.id(), ORGANIZATION_ID)
                                .orElseThrow();

                FindingEntity persistedSecond = findingRepository
                                .findByIdAndOrganizationId(second.id(), ORGANIZATION_ID)
                                .orElseThrow();

                assertEquals(TARGET_DUE_AT, persistedFirst.getDueAt());
                assertEquals(TARGET_DUE_AT, persistedSecond.getDueAt());

                List<FindingAuditEntity> auditEvents = findingAuditRepository.findAll();

                assertEquals(2, auditEvents.size());

                Set<UUID> auditedFindingIds = new HashSet<>();

                for (FindingAuditEntity event : auditEvents) {
                        assertEquals(AuditAction.DUE_DATE_CHANGED, event.getAction());
                        auditedFindingIds.add(event.getFindingId());
                }

                assertEquals(
                                Set.of(first.id(), second.id()),
                                auditedFindingIds);
                assertTrue(auditEvents.stream()
                                .allMatch(event -> event.getOrganizationId()
                                                .equals(ORGANIZATION_ID)));
        }

        @Test
        void deberiaEliminarYAuditarTodasLasFechasEnPostgreSQL() {
                Finding first = findingService.create(
                                "Primer hallazgo de integración",
                                "Descripción del primer hallazgo",
                                FindingSeverity.HIGH);
                Finding second = findingService.create(
                                "Segundo hallazgo de integración",
                                "Descripción del segundo hallazgo",
                                FindingSeverity.MEDIUM);

                findingService.update(
                                first.id(),
                                first.title(),
                                first.description(),
                                first.severity(),
                                TARGET_DUE_AT);
                findingService.update(
                                second.id(),
                                second.title(),
                                second.description(),
                                second.severity(),
                                TARGET_DUE_AT);
                findingAuditRepository.deleteAll();

                List<Finding> updatedFindings = bulkDueDateService.updateDueDates(
                                List.of(first.id(), second.id()),
                                null);

                assertEquals(2, updatedFindings.size());
                assertTrue(updatedFindings.stream()
                                .allMatch(finding -> finding.dueAt() == null));
                assertNull(findingRepository.findByIdAndOrganizationId(
                                first.id(), ORGANIZATION_ID)
                                .orElseThrow()
                                .getDueAt());
                assertNull(findingRepository.findByIdAndOrganizationId(
                                second.id(), ORGANIZATION_ID)
                                .orElseThrow()
                                .getDueAt());

                List<FindingAuditEntity> auditEvents = findingAuditRepository.findAll();
                assertEquals(2, auditEvents.size());
                assertTrue(auditEvents.stream()
                                .allMatch(event -> event.getAction() == AuditAction.DUE_DATE_CHANGED));
                assertTrue(auditEvents.stream()
                                .allMatch(event -> event.getOrganizationId()
                                                .equals(ORGANIZATION_ID)));
        }
}
