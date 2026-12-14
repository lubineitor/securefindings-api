package com.securefindings.comment.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.securefindings.audit.application.AuditService;
import com.securefindings.comment.domain.FindingCommentRevision;
import com.securefindings.comment.persistence.FindingCommentRepository;
import com.securefindings.comment.persistence.FindingCommentRevisionEntity;
import com.securefindings.comment.persistence.FindingCommentRevisionRepository;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingCommentHistoryServiceTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    private static final UUID FINDING_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000101");

    private static final UUID COMMENT_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000201");

    @Mock
    private FindingCommentRepository commentRepository;

    @Mock
    private FindingCommentRevisionRepository revisionRepository;

    @Mock
    private FindingRepository findingRepository;

    @Mock
    private OrganizationContext organizationContext;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private FindingCommentService commentService;

    @Test
    void deberiaDevolverElHistorialPaginadoDeLaOrganizacionActual() {
        FindingCommentRevision revision = new FindingCommentRevision(
                UUID.randomUUID(),
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID,
                "Texto anterior",
                "Texto actualizado",
                "analista",
                Instant.parse("2026-12-14T10:00:00Z"),
                "request-123");

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(commentRepository.existsByIdAndFindingIdAndOrganizationId(
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID))
                .thenReturn(true);
        when(revisionRepository
                .findByCommentIdAndFindingIdAndOrganizationIdOrderByEditedAtAscIdAsc(
                        eq(COMMENT_ID),
                        eq(FINDING_ID),
                        eq(ORGANIZATION_ID),
                        any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        java.util.List.of(
                                new FindingCommentRevisionEntity(revision)),
                        invocation.getArgument(3),
                        1));

        Page<FindingCommentRevision> result = commentService.findHistory(
                FINDING_ID,
                COMMENT_ID,
                0,
                20);

        assertEquals(1, result.getTotalElements());
        assertEquals("Texto anterior", result.getContent().get(0).previousContent());
        assertEquals("Texto actualizado", result.getContent().get(0).newContent());
        assertEquals("analista", result.getContent().get(0).editor());
        assertEquals("request-123", result.getContent().get(0).requestId());

        verify(revisionRepository)
                .findByCommentIdAndFindingIdAndOrganizationIdOrderByEditedAtAscIdAsc(
                        eq(COMMENT_ID),
                        eq(FINDING_ID),
                        eq(ORGANIZATION_ID),
                        any(Pageable.class));
    }

    @Test
    void deberiaDevolverElHistorialAunqueElComentarioYaNoExista() {
        FindingCommentRevision revision = new FindingCommentRevision(
                UUID.randomUUID(),
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID,
                "Texto anterior",
                "Texto actualizado",
                "analista",
                Instant.parse("2026-12-14T10:00:00Z"),
                null);

        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(commentRepository.existsByIdAndFindingIdAndOrganizationId(
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID))
                .thenReturn(false);
        when(revisionRepository.existsByCommentIdAndFindingIdAndOrganizationId(
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID))
                .thenReturn(true);
        when(revisionRepository
                .findByCommentIdAndFindingIdAndOrganizationIdOrderByEditedAtAscIdAsc(
                        eq(COMMENT_ID),
                        eq(FINDING_ID),
                        eq(ORGANIZATION_ID),
                        any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        java.util.List.of(
                                new FindingCommentRevisionEntity(revision)),
                        invocation.getArgument(3),
                        1));

        Page<FindingCommentRevision> result = commentService.findHistory(
                FINDING_ID,
                COMMENT_ID,
                0,
                20);

        assertEquals(1, result.getTotalElements());
        assertEquals(COMMENT_ID, result.getContent().get(0).commentId());
    }

    @Test
    void deberiaRechazarUnComentarioSinHistorialEnLaOrganizacion() {
        when(organizationContext.currentOrganizationId())
                .thenReturn(ORGANIZATION_ID);
        when(commentRepository.existsByIdAndFindingIdAndOrganizationId(
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID))
                .thenReturn(false);
        when(revisionRepository.existsByCommentIdAndFindingIdAndOrganizationId(
                COMMENT_ID,
                FINDING_ID,
                ORGANIZATION_ID))
                .thenReturn(false);

        assertThrows(
                FindingCommentNotFoundException.class,
                () -> commentService.findHistory(
                        FINDING_ID,
                        COMMENT_ID,
                        0,
                        20));

        verifyNoInteractions(findingRepository);
    }
}