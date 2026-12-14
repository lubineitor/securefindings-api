package com.securefindings.comment.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.securefindings.audit.application.AuditService;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.comment.domain.FindingComment;
import com.securefindings.comment.persistence.FindingCommentEntity;
import com.securefindings.comment.persistence.FindingCommentRepository;
import com.securefindings.comment.persistence.FindingCommentRevisionRepository;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;

@ExtendWith(MockitoExtension.class)
class FindingCommentUpdateServiceTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        @Mock
        private FindingCommentRepository commentRepository;

        @Mock
        private FindingRepository findingRepository;

        @Mock
        private OrganizationContext organizationContext;

        @Mock
        private AuditService auditService;

        @Mock
        private FindingCommentRevisionRepository revisionRepository;

        @InjectMocks
        private FindingCommentService commentService;

        @AfterEach
        void limpiarContextoDeSeguridad() {
                SecurityContextHolder.clearContext();
        }

        @Test
        void deberiaPermitirAlAutorEditarElComentarioYRegistrarAuditoria() {
                FindingComment original = comentario("analista");
                prepararComentario(original);
                prepararGuardado();
                autenticar("analista", "ROLE_ANALYST");

                FindingComment updated = commentService.update(
                                original.findingId(),
                                original.id(),
                                "Contenido corregido");

                assertEquals("Contenido corregido", updated.content());
                assertEquals(original.author(), updated.author());
                assertEquals(original.createdAt(), updated.createdAt());
                assertNotNull(updated.updatedAt());

                verify(commentRepository).save(any(FindingCommentEntity.class));
                verify(auditService).register(
                                original.findingId(),
                                AuditAction.COMMENT_EDITED,
                                "analista");
        }

        @Test
        void deberiaPermitirAlAdministradorEditarElComentarioDeOtroUsuario() {
                FindingComment original = comentario("otro-analista");
                prepararComentario(original);
                prepararGuardado();
                autenticar("admin", "ROLE_ADMIN");

                FindingComment updated = commentService.update(
                                original.findingId(),
                                original.id(),
                                "Contenido editado por administración");

                assertEquals(
                                "Contenido editado por administración",
                                updated.content());
                assertNotNull(updated.updatedAt());

                verify(commentRepository).save(any(FindingCommentEntity.class));
                verify(auditService).register(
                                original.findingId(),
                                AuditAction.COMMENT_EDITED,
                                "admin");
        }

        @Test
        void noDeberiaPermitirEditarElComentarioDeOtroAnalista() {
                FindingComment original = comentario("propietario");
                prepararComentario(original);
                autenticar("otro-usuario", "ROLE_ANALYST");

                assertThrows(
                                AccessDeniedException.class,
                                () -> commentService.update(
                                                original.findingId(),
                                                original.id(),
                                                "Intento de edición"));

                verify(commentRepository, never())
                                .save(any(FindingCommentEntity.class));
                verify(auditService, never()).register(
                                any(UUID.class),
                                any(AuditAction.class),
                                any(String.class));
        }

        @Test
        void deberiaDevolverNoEncontradoSiElComentarioNoPerteneceAlHallazgoYOrganizacion() {
                UUID findingId = UUID.randomUUID();
                UUID commentId = UUID.randomUUID();

                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);
                when(commentRepository.findByIdAndFindingIdAndOrganizationId(
                                commentId,
                                findingId,
                                ORGANIZATION_ID))
                                .thenReturn(Optional.empty());

                assertThrows(
                                FindingCommentNotFoundException.class,
                                () -> commentService.update(
                                                findingId,
                                                commentId,
                                                "Contenido"));

                verify(commentRepository, never())
                                .save(any(FindingCommentEntity.class));
                verify(auditService, never()).register(
                                any(UUID.class),
                                any(AuditAction.class),
                                any(String.class));
        }

        private FindingComment comentario(String author) {
                return new FindingComment(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                ORGANIZATION_ID,
                                author,
                                "Contenido original",
                                Instant.parse("2026-12-01T10:00:00Z"),
                                null);
        }

        private void prepararComentario(FindingComment comment) {
                when(organizationContext.currentOrganizationId())
                                .thenReturn(ORGANIZATION_ID);
                when(commentRepository.findByIdAndFindingIdAndOrganizationId(
                                comment.id(),
                                comment.findingId(),
                                ORGANIZATION_ID))
                                .thenReturn(Optional.of(new FindingCommentEntity(comment)));
        }

        private void prepararGuardado() {
                when(commentRepository.save(any(FindingCommentEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));
        }

        private void autenticar(String username, String role) {
                SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(
                                                username,
                                                "token",
                                                List.of(new SimpleGrantedAuthority(role))));
        }
}