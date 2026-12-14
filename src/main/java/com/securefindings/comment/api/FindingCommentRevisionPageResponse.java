package com.securefindings.comment.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.data.domain.Page;

import com.securefindings.comment.domain.FindingCommentRevision;

public record FindingCommentRevisionPageResponse(
        List<FindingCommentRevisionResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    public static FindingCommentRevisionPageResponse from(
            Page<FindingCommentRevision> revisionPage) {
        List<FindingCommentRevisionResponse> content = new ArrayList<>(revisionPage.getContent().size());

        for (FindingCommentRevision revision : revisionPage.getContent()) {
            content.add(FindingCommentRevisionResponse.from(
                    Objects.requireNonNull(
                            revision,
                            "La página contiene una revisión nula")));
        }

        return new FindingCommentRevisionPageResponse(
                List.copyOf(content),
                revisionPage.getNumber(),
                revisionPage.getSize(),
                revisionPage.getTotalElements(),
                revisionPage.getTotalPages(),
                revisionPage.isFirst(),
                revisionPage.isLast());
    }
}