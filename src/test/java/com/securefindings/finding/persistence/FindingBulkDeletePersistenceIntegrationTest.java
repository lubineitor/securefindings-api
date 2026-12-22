package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

import com.securefindings.asset.persistence.AssetAuditRepository;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.application.FindingBulkDeleteService;
import com.securefindings.finding.application.FindingNotFoundException;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingBulkDeletePersistenceIntegrationTest {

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
    static void registerPostgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private FindingRepository findingRepository;
    @Autowired
    private AssetRepository assetRepository;
    @Autowired
    private AssetAuditRepository assetAuditRepository;
    @Autowired
    private FindingAuditRepository findingAuditRepository;
    @Autowired
    private FindingService findingService;
    @Autowired
    private FindingBulkDeleteService bulkDeleteService;

    @BeforeEach
    void cleanDatabase() {
        assetAuditRepository.deleteAll();
        findingAuditRepository.deleteAll();
        findingRepository.deleteAll();
        assetRepository.deleteAll();
    }

    @Test
    void deberiaEliminarTodoElLoteYConservarLaAuditoria() {
        Finding first = findingService.create(
                "Primer hallazgo para eliminar",
                "Descripción del primer hallazgo",
                FindingSeverity.HIGH);
        Finding second = findingService.create(
                "Segundo hallazgo para eliminar",
                "Descripción del segundo hallazgo",
                FindingSeverity.MEDIUM);

        List<UUID> deletedIds = bulkDeleteService.delete(
                List.of(first.id(), second.id()));

        assertEquals(List.of(first.id(), second.id()), deletedIds);
        assertFalse(findingRepository.existsByIdAndOrganizationId(
                first.id(), ORGANIZATION_ID));
        assertFalse(findingRepository.existsByIdAndOrganizationId(
                second.id(), ORGANIZATION_ID));
        assertEquals(
                2,
                findingAuditRepository.findAll().stream()
                        .filter(event -> event.getAction() == AuditAction.DELETED)
                        .count());
    }

    @Test
    void noDeberiaEliminarNingunHallazgoSiUnoNoPerteneceALaOrganizacion() {
        Finding finding = findingService.create(
                "Hallazgo que debe conservarse",
                "Descripción del hallazgo",
                FindingSeverity.HIGH);
        UUID unknownId = UUID.fromString(
                "99999999-9999-9999-9999-999999999999");

        assertThrows(
                FindingNotFoundException.class,
                () -> bulkDeleteService.delete(List.of(finding.id(), unknownId)));

        assertEquals(finding.id(), findingRepository.findByIdAndOrganizationId(
                finding.id(), ORGANIZATION_ID).orElseThrow().getId());
        assertEquals(
                1,
                findingAuditRepository.findAll().stream()
                        .filter(event -> event.getAction() == AuditAction.CREATED)
                        .count());
    }
}
