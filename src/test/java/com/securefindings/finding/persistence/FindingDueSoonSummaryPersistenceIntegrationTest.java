package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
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

import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingDueSoonSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingDueSoonSummaryPersistenceIntegrationTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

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
        private FindingDueSoonService dueSoonService;

        @BeforeEach
        void limpiarBaseDeDatos() {
                findingAuditRepository.deleteAll();
                findingRepository.deleteAll();
        }

        @Test
        void deberiaCalcularElResumenDesdePostgreSQL() {
                Instant now = Instant.now();

                Finding openHigh = Finding.create(
                                "Hallazgo abierto próximo",
                                "Vence dentro de la ventana",
                                FindingSeverity.HIGH,
                                null,
                                now.plusSeconds(60 * 60));

                Finding inProgressMedium = Finding.create(
                                "Hallazgo en curso próximo",
                                "También vence dentro de la ventana",
                                FindingSeverity.MEDIUM,
                                null,
                                now.plusSeconds(3L * 24 * 60 * 60))
                                .withStatus(FindingStatus.IN_PROGRESS);

                Finding overdue = Finding.create(
                                "Hallazgo vencido",
                                "Su fecha límite ya pasó",
                                FindingSeverity.CRITICAL,
                                null,
                                now.minusSeconds(60));

                Finding resolved = Finding.create(
                                "Hallazgo resuelto",
                                "No debe contar aunque venza pronto",
                                FindingSeverity.LOW,
                                null,
                                now.plusSeconds(60 * 60))
                                .withStatus(FindingStatus.RESOLVED);

                findingRepository.saveAll(List.of(
                                new FindingEntity(openHigh, ORGANIZATION_ID),
                                new FindingEntity(inProgressMedium, ORGANIZATION_ID),
                                new FindingEntity(overdue, ORGANIZATION_ID),
                                new FindingEntity(resolved, ORGANIZATION_ID)));
                findingRepository.flush();

                FindingDueSoonSummary summary = dueSoonService.getDueSoonSummary(7);

                assertEquals(2L, summary.total());
                assertEquals(1L, summary.byStatus().get(FindingStatus.OPEN));
                assertEquals(
                                1L,
                                summary.byStatus().get(FindingStatus.IN_PROGRESS));
                assertEquals(0L, summary.byStatus().get(FindingStatus.RESOLVED));

                assertEquals(1L, summary.bySeverity().get(FindingSeverity.HIGH));
                assertEquals(
                                1L,
                                summary.bySeverity().get(FindingSeverity.MEDIUM));
                assertEquals(
                                0L,
                                summary.bySeverity().get(FindingSeverity.CRITICAL));
                assertEquals(0L, summary.bySeverity().get(FindingSeverity.LOW));
        }
}