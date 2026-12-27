package com.securefindings.finding.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
import com.securefindings.asset.persistence.AssetAuditRepository;
import com.securefindings.asset.persistence.AssetRepository;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.audit.persistence.FindingAuditEntity;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.finding.application.FindingBulkAssetService;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingBulkAssetPersistenceIntegrationTest {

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
    private AssetService assetService;
    @Autowired
    private FindingService findingService;
    @Autowired
    private FindingBulkAssetService bulkAssetService;

    @BeforeEach
    void cleanDatabase() {
        assetAuditRepository.deleteAll();
        findingAuditRepository.deleteAll();
        findingRepository.deleteAll();
        assetRepository.deleteAll();
    }

    @Test
    void deberiaAsociarYDesvincularActivosYAuditarCadaHallazgo() {
        Asset asset = assetService.create(
                "API de integración",
                "integration-api",
                AssetType.API,
                AssetEnvironment.PRODUCTION,
                AssetCriticality.HIGH);
        Finding first = findingService.create(
                "Primer hallazgo de integración",
                "Descripción del primer hallazgo",
                FindingSeverity.HIGH);
        Finding second = findingService.create(
                "Segundo hallazgo de integración",
                "Descripción del segundo hallazgo",
                FindingSeverity.MEDIUM);
        findingAuditRepository.deleteAll();

        List<Finding> linked = bulkAssetService.updateAsset(
                List.of(first.id(), second.id()),
                asset.id());

        assertEquals(2, linked.size());
        assertTrue(linked.stream().allMatch(finding -> asset.id().equals(finding.assetId())));

        List<Finding> unlinked = bulkAssetService.updateAsset(
                List.of(first.id(), second.id()),
                null);

        assertEquals(2, unlinked.size());
        assertTrue(unlinked.stream().allMatch(finding -> finding.assetId() == null));
        assertNull(findingRepository.findByIdAndOrganizationId(
                first.id(), ORGANIZATION_ID).orElseThrow().getAssetId());
        assertNull(findingRepository.findByIdAndOrganizationId(
                second.id(), ORGANIZATION_ID).orElseThrow().getAssetId());

        List<FindingAuditEntity> auditEvents = findingAuditRepository.findAll();
        assertEquals(4, auditEvents.size());
        assertTrue(auditEvents.stream()
                .allMatch(event -> event.getAction() == AuditAction.ASSET_LINK_CHANGED));
        assertTrue(auditEvents.stream()
                .allMatch(event -> event.getOrganizationId().equals(ORGANIZATION_ID)));
        assertEquals(
                Set.of(first.id(), second.id()),
                auditEvents.stream()
                        .map(event -> event.getFindingId())
                        .collect(Collectors.toSet()));
    }
}
