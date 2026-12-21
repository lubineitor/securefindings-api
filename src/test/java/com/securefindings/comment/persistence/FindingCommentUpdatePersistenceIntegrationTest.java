package com.securefindings.comment.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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

import com.securefindings.audit.domain.AuditAction;
import com.securefindings.audit.persistence.FindingAuditEntity;
import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.comment.application.FindingCommentService;
import com.securefindings.comment.domain.FindingComment;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingCommentUpdatePersistenceIntegrationTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer(
                        "postgres:17-alpine")
                        .withDatabaseName("securefindings_test")
                        .withUsername("securefindings_test")
                        .withPassword("securefindings_test");

        @Autowired
        private FindingCommentService commentService;

        @Autowired
        private FindingCommentRepository commentRepository;

        @Autowired
        private FindingRepository findingRepository;

        @Autowired
        private FindingAuditRepository auditRepository;

        @DynamicPropertySource
        static void registerPostgresProperties(DynamicPropertyRegistry registry) {
                registry.add("spring.datasource.url", postgres::getJdbcUrl);
                registry.add("spring.datasource.username", postgres::getUsername);
                registry.add("spring.datasource.password", postgres::getPassword);
        }

        @BeforeEach
        void limpiarDatos() {
                auditRepository.deleteAll();
                commentRepository.deleteAll();
                findingRepository.deleteAll();
        }

        @Test
        void deberiaPersistirElContenidoEditadoLaFechaYLaAuditoria() {
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);

                findingRepository.saveAndFlush(
                                new FindingEntity(finding, ORGANIZATION_ID));

                Instant createdAt = Instant.now()
                                .truncatedTo(ChronoUnit.MICROS)
                                .minusSeconds(60);

                FindingComment original = new FindingComment(
                                UUID.randomUUID(),
                                finding.id(),
                                ORGANIZATION_ID,
                                "system",
                                "Contenido inicial",
                                createdAt,
                                null);

                commentRepository.saveAndFlush(
                                new FindingCommentEntity(original));

                FindingComment updated = commentService.update(
                                finding.id(),
                                original.id(),
                                "Contenido actualizado");

                assertEquals("Contenido actualizado", updated.content());
                assertEquals(original.createdAt(), updated.createdAt());
                assertNotNull(updated.updatedAt());

                Page<FindingAuditEntity> auditPage = auditRepository
                                .findByFindingIdAndOrganizationIdAndActionOrderByOccurredAtAsc(
                                                finding.id(),
                                                ORGANIZATION_ID,
                                                AuditAction.COMMENT_EDITED,
                                                PageRequest.of(0, 10));

                assertEquals(1, auditPage.getTotalElements());
                assertEquals(
                                AuditAction.COMMENT_EDITED,
                                auditPage.getContent().get(0).getAction());
                assertEquals("system", auditPage.getContent().get(0).getActor());
        }
}