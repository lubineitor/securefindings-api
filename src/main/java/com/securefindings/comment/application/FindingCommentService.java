package com.securefindings.comment.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.securefindings.audit.application.AuditService;
import com.securefindings.audit.domain.AuditAction;
import com.securefindings.comment.domain.FindingComment;
import com.securefindings.comment.domain.FindingCommentRevision;
import com.securefindings.comment.persistence.FindingCommentEntity;
import com.securefindings.comment.persistence.FindingCommentRepository;
import com.securefindings.comment.persistence.FindingCommentRevisionEntity;
import com.securefindings.comment.persistence.FindingCommentRevisionRepository;
import com.securefindings.finding.application.FindingNotFoundException;
import com.securefindings.finding.persistence.FindingRepository;
import com.securefindings.security.OrganizationContext;
import com.securefindings.security.RequestCorrelationFilter;

@Service
@Transactional(readOnly = true)
public class FindingCommentService {

        private static final String SYSTEM_ACTOR = "system";
        private static final String ADMIN_ROLE = "ROLE_ADMIN";
        public static final int MAX_HISTORY_EXPORT_ROWS = 1_000;

        private final FindingCommentRepository commentRepository;
        private final FindingCommentRevisionRepository revisionRepository;
        private final FindingRepository findingRepository;
        private final OrganizationContext organizationContext;
        private final AuditService auditService;

        public FindingCommentService(
                        FindingCommentRepository commentRepository,
                        FindingCommentRevisionRepository revisionRepository,
                        FindingRepository findingRepository,
                        OrganizationContext organizationContext,
                        AuditService auditService) {
                this.commentRepository = Objects.requireNonNull(commentRepository);
                this.revisionRepository = Objects.requireNonNull(revisionRepository);
                this.findingRepository = Objects.requireNonNull(findingRepository);
                this.organizationContext = Objects.requireNonNull(organizationContext);
                this.auditService = Objects.requireNonNull(auditService);
        }

        @Transactional
        public FindingComment create(UUID findingId, String content) {
                UUID organizationId = organizationContext.currentOrganizationId();

                ensureFindingBelongsToOrganization(findingId, organizationId);

                String actor = currentActor();
                FindingComment comment = FindingComment.create(
                                findingId,
                                organizationId,
                                actor,
                                content);

                FindingComment savedComment = commentRepository
                                .save(new FindingCommentEntity(comment))
                                .toDomain();

                auditService.register(findingId, AuditAction.COMMENTED, actor);

                return savedComment;
        }

        @Transactional
        public FindingComment update(
                        UUID findingId,
                        UUID commentId,
                        String content) {
                UUID organizationId = organizationContext.currentOrganizationId();

                FindingCommentEntity entity = commentRepository
                                .findByIdAndFindingIdAndOrganizationId(
                                                commentId,
                                                findingId,
                                                organizationId)
                                .orElseThrow(() -> new FindingCommentNotFoundException(commentId));

                FindingComment current = entity.toDomain();
                String actor = currentActor();

                if (!current.author().equals(actor) && !isAdmin()) {
                        throw new AccessDeniedException(
                                        "Solo el autor del comentario o un administrador puede editarlo");
                }

                FindingComment updated = current.withContent(content);

                if (current.content().equals(updated.content())) {
                        return current;
                }

                FindingCommentRevision revision = FindingCommentRevision.create(
                                current.id(),
                                current.findingId(),
                                current.organizationId(),
                                current.content(),
                                updated.content(),
                                actor,
                                updated.updatedAt(),
                                RequestCorrelationFilter.currentRequestId());

                revisionRepository.save(new FindingCommentRevisionEntity(revision));

                entity.updateContent(updated.content(), updated.updatedAt());

                FindingComment savedComment = commentRepository.save(entity).toDomain();

                auditService.register(
                                findingId,
                                AuditAction.COMMENT_EDITED,
                                actor);

                return savedComment;
        }

        public Page<FindingComment> findPageByFindingId(
                        UUID findingId,
                        int page,
                        int size) {
                UUID organizationId = organizationContext.currentOrganizationId();

                ensureFindingBelongsToOrganization(findingId, organizationId);

                Pageable pageable = PageRequest.of(page, size);

                return commentRepository
                                .findByFindingIdAndOrganizationIdOrderByCreatedAtAscIdAsc(
                                                findingId,
                                                organizationId,
                                                pageable)
                                .map(this::toDomain);
        }

        public Page<FindingCommentRevision> findHistory(
                        UUID findingId,
                        UUID commentId,
                        int page,
                        int size) {
                UUID organizationId = organizationContext.currentOrganizationId();

                boolean commentExists = commentRepository
                                .existsByIdAndFindingIdAndOrganizationId(
                                                commentId,
                                                findingId,
                                                organizationId);

                boolean historyExists = revisionRepository
                                .existsByCommentIdAndFindingIdAndOrganizationId(
                                                commentId,
                                                findingId,
                                                organizationId);

                if (!commentExists && !historyExists) {
                        throw new FindingCommentNotFoundException(commentId);
                }

                Pageable pageable = PageRequest.of(
                                page,
                                size,
                                Sort.by(
                                                Sort.Order.asc("editedAt"),
                                                Sort.Order.asc("id")));

                return revisionRepository
                                .findByCommentIdAndFindingIdAndOrganizationIdOrderByEditedAtAscIdAsc(
                                                commentId,
                                                findingId,
                                                organizationId,
                                                pageable)
                                .map(this::toRevisionDomain);
        }

        public List<FindingCommentRevision> findHistoryForExport(
                        UUID findingId,
                        UUID commentId) {
                Page<FindingCommentRevision> history = findHistory(
                                findingId,
                                commentId,
                                0,
                                MAX_HISTORY_EXPORT_ROWS + 1);

                if (history.getTotalElements() > MAX_HISTORY_EXPORT_ROWS
                                || history.getContent().size() > MAX_HISTORY_EXPORT_ROWS) {
                        throw new FindingCommentHistoryExportLimitExceededException(
                                        MAX_HISTORY_EXPORT_ROWS);
                }

                return List.copyOf(history.getContent());
        }

        private void ensureFindingBelongsToOrganization(
                        UUID findingId,
                        UUID organizationId) {
                findingRepository
                                .findByIdAndOrganizationId(findingId, organizationId)
                                .orElseThrow(() -> new FindingNotFoundException(findingId));
        }

        private FindingComment toDomain(FindingCommentEntity entity) {
                return Objects.requireNonNull(
                                entity,
                                "El repositorio devolvió una entidad nula")
                                .toDomain();
        }

        private FindingCommentRevision toRevisionDomain(
                        FindingCommentRevisionEntity entity) {
                return Objects.requireNonNull(
                                entity,
                                "El repositorio devolvió una revisión nula")
                                .toDomain();
        }

        private boolean isAdmin() {
                Authentication authentication = SecurityContextHolder
                                .getContext()
                                .getAuthentication();

                return authentication != null
                                && authentication.getAuthorities().stream()
                                                .anyMatch(authority -> ADMIN_ROLE.equals(
                                                                authority.getAuthority()));
        }

        private String currentActor() {
                Authentication authentication = SecurityContextHolder
                                .getContext()
                                .getAuthentication();

                if (authentication == null || !authentication.isAuthenticated()) {
                        return SYSTEM_ACTOR;
                }

                if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
                        String preferredUsername = jwtAuthentication
                                        .getToken()
                                        .getClaimAsString("preferred_username");

                        if (preferredUsername != null && !preferredUsername.isBlank()) {
                                return preferredUsername;
                        }
                }

                String name = authentication.getName();

                return name == null || name.isBlank()
                                ? SYSTEM_ACTOR
                                : name;
        }
}