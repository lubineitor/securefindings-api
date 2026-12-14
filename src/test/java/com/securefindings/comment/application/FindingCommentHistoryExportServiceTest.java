package com.securefindings.comment.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class FindingCommentHistoryExportServiceTest {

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
    void deberiaExportarLasRevisionesDeLaOrganizacionActual() {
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
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(3);
                    return new PageImpl<>(
                            List.of(new FindingCommentRevisionEntity(revision)),
                            pageable,
                            1);
                });

        List<FindingCommentRevision> result = commentService.findHistoryForExport(FINDING_ID, COMMENT_ID);

        assertEquals(1, result.size());
        assertEquals("Texto anterior", result.get(0).previousContent());
        assertEquals("Texto actualizado", result.get(0).newContent());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(revisionRepository)
                .findByCommentIdAndFindingIdAndOrganizationIdOrderByEditedAtAscIdAsc(
                        eq(COMMENT_ID),
                        eq(FINDING_ID),
                        eq(ORGANIZATION_ID),
                        pageableCaptor.capture());

        assertEquals(
                FindingCommentService.MAX_HISTORY_EXPORT_ROWS + 1,
                pageableCaptor.getValue().getPageSize());
    }

    @Test
    void deberiaRechazarLaExportacionQueSuperaElLimite() {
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
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(3);
                    return new PageImpl<FindingCommentRevisionEntity>(
                            List.of(),
                            pageable,
                            FindingCommentService.MAX_HISTORY_EXPORT_ROWS + 1);
                });

        assertThrows(
                FindingCommentHistoryExportLimitExceededException.class,
                () -> commentService.findHistoryForExport(
                        FINDING_ID,
                        COMMENT_ID));
    }
}