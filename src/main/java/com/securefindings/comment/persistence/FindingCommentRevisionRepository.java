package com.securefindings.comment.persistence;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FindingCommentRevisionRepository
        extends JpaRepository<FindingCommentRevisionEntity, UUID> {

    Page<FindingCommentRevisionEntity> findByCommentIdAndFindingIdAndOrganizationIdOrderByEditedAtAscIdAsc(
            UUID commentId,
            UUID findingId,
            UUID organizationId,
            Pageable pageable);

    boolean existsByCommentIdAndFindingIdAndOrganizationId(
            UUID commentId,
            UUID findingId,
            UUID organizationId);

    boolean existsByOrganizationId(UUID organizationId);
}