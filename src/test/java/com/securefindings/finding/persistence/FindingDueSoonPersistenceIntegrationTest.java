package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;

@Testcontainers
@SpringBootTest
class FindingDueSoonPersistenceIntegrationTest {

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

    @BeforeEach
    void limpiarBaseDeDatos() {
        findingAuditRepository.deleteAll();
        findingRepository.deleteAll();
    }

    @Test
    void deberiaFiltrarPorRangoFechaEstadoYOrdenarPorVencimiento() {
        Instant now = Instant.now();
        Instant upperBound = now.plusSeconds(7L * 24 * 60 * 60);

        Finding dueSoon = Finding.create(
                "Hallazgo próximo",
                "Dentro del rango",
                FindingSeverity.HIGH,
                null,
                now.plusSeconds(60));

        Finding dueAtUpperBound = Finding.create(
                "Hallazgo en el límite",
                "El límite superior es inclusivo",
                FindingSeverity.MEDIUM,
                null,
                upperBound)
                .withStatus(FindingStatus.IN_PROGRESS);

        Finding dueNow = Finding.create(
                "Vence ahora",
                "El instante actual pertenece a vencidos",
                FindingSeverity.LOW,
                null,
                now);

        Finding overdue = Finding.create(
                "Hallazgo vencido",
                "Anterior al instante actual",
                FindingSeverity.HIGH,
                null,
                now.minusSeconds(1));

        Finding outsideWindow = Finding.create(
                "Hallazgo fuera del rango",
                "Vence después de siete días",
                FindingSeverity.MEDIUM,
                null,
                now.plusSeconds(8L * 24 * 60 * 60));

        Finding resolved = Finding.create(
                "Hallazgo resuelto",
                "Los hallazgos resueltos no se incluyen",
                FindingSeverity.LOW,
                null,
                now.plusSeconds(3600))
                .withStatus(FindingStatus.RESOLVED);

        findingRepository.saveAll(List.of(
                new FindingEntity(dueSoon, ORGANIZATION_ID),
                new FindingEntity(dueAtUpperBound, ORGANIZATION_ID),
                new FindingEntity(dueNow, ORGANIZATION_ID),
                new FindingEntity(overdue, ORGANIZATION_ID),
                new FindingEntity(outsideWindow, ORGANIZATION_ID),
                new FindingEntity(resolved, ORGANIZATION_ID)));
        findingRepository.flush();

        Page<FindingEntity> result = findingRepository
                .findByOrganizationIdAndDueAtGreaterThanAndDueAtLessThanEqualAndStatusIn(
                        ORGANIZATION_ID,
                        now,
                        upperBound,
                        List.of(
                                FindingStatus.OPEN,
                                FindingStatus.IN_PROGRESS),
                        PageRequest.of(
                                0,
                                20,
                                Sort.by(
                                        Sort.Order.asc("dueAt"),
                                        Sort.Order.asc("id"))));

        assertEquals(2, result.getTotalElements());
        assertEquals(2, result.getContent().size());
        assertEquals(dueSoon.id(), result.getContent().get(0).getId());
        assertEquals(
                dueAtUpperBound.id(),
                result.getContent().get(1).getId());
    }
}