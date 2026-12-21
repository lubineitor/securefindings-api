package com.securefindings.comment.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.securefindings.audit.persistence.FindingAuditRepository;
import com.securefindings.comment.application.FindingCommentService;
import com.securefindings.comment.domain.FindingComment;
import com.securefindings.comment.domain.FindingCommentRevision;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.persistence.FindingEntity;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.WithSystemOrganization;

@Testcontainers
@SpringBootTest
@WithSystemOrganization
class FindingCommentHistoryPersistenceIntegrationTest {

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
        private FindingCommentRevisionRepository revisionRepository;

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
                revisionRepository.deleteAll();
                commentRepository.deleteAll();
                findingRepository.deleteAll();
        }

        @Test
        void deberiaPersistirLasRevisionesYConservarlasAlEliminarElComentario() {
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);

                findingRepository.saveAndFlush(
                                new FindingEntity(finding, ORGANIZATION_ID));

                FindingComment comment = new FindingComment(
                                UUID.randomUUID(),
                                finding.id(),
                                ORGANIZATION_ID,
                                "system",
                                "Contenido original",
                                Instant.parse("2026-12-14T10:00:00Z"),
                                null);

                commentRepository.saveAndFlush(
                                new FindingCommentEntity(comment));

                commentService.update(
                                finding.id(),
                                comment.id(),
                                "Primer cambio");

                commentService.update(
                                finding.id(),
                                comment.id(),
                                "Segundo cambio");

                Page<FindingCommentRevision> history = commentService.findHistory(
                                finding.id(),
                                comment.id(),
                                0,
                                20);

                assertEquals(2, history.getTotalElements());
                assertEquals(
                                "Contenido original",
                                history.getContent().get(0).previousContent());
                assertEquals(
                                "Primer cambio",
                                history.getContent().get(0).newContent());
                assertEquals(
                                "Primer cambio",
                                history.getContent().get(1).previousContent());
                assertEquals(
                                "Segundo cambio",
                                history.getContent().get(1).newContent());

                commentRepository.deleteById(comment.id());
                commentRepository.flush();

                Page<FindingCommentRevision> retainedHistory = commentService.findHistory(
                                finding.id(),
                                comment.id(),
                                0,
                                20);

                assertEquals(2, retainedHistory.getTotalElements());
        }
}