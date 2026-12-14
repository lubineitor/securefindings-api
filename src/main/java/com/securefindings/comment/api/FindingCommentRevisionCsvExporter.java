package com.securefindings.comment.api;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.securefindings.comment.domain.FindingCommentRevision;

@Component
public class FindingCommentRevisionCsvExporter {

    private static final List<String> HEADERS = List.of(
            "id",
            "commentId",
            "findingId",
            "previousContent",
            "newContent",
            "editor",
            "editedAt",
            "requestId");

    public String toCsv(List<FindingCommentRevision> revisions) {
        Objects.requireNonNull(revisions, "Las revisiones no pueden ser nulas");

        StringBuilder csv = new StringBuilder();
        appendRow(csv, HEADERS);

        for (FindingCommentRevision revision : revisions) {
            FindingCommentRevision value = Objects.requireNonNull(
                    revision,
                    "La lista contiene una revisión nula");

            appendRow(csv, List.of(
                    value.id().toString(),
                    value.commentId().toString(),
                    value.findingId().toString(),
                    value.previousContent(),
                    value.newContent(),
                    value.editor(),
                    value.editedAt().toString(),
                    value.requestId() == null ? "" : value.requestId()));
        }

        return csv.toString();
    }

    private void appendRow(StringBuilder csv, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                csv.append(',');
            }

            csv.append('"')
                    .append(escapeCsvValue(values.get(index)))
                    .append('"');
        }

        csv.append("\r\n");
    }

    private String escapeCsvValue(String value) {
        return neutralizeSpreadsheetFormula(value)
                .replace("\"", "\"\"");
    }

    private String neutralizeSpreadsheetFormula(String value) {
        if (value.isEmpty()) {
            return value;
        }

        if (value.charAt(0) == '\t'
                || value.charAt(0) == '\r'
                || value.charAt(0) == '\n') {
            return "'" + value;
        }

        int firstNonWhitespace = 0;

        while (firstNonWhitespace < value.length()
                && isLeadingWhitespace(value.charAt(firstNonWhitespace))) {
            firstNonWhitespace++;
        }

        if (firstNonWhitespace < value.length()
                && "=+-@".indexOf(value.charAt(firstNonWhitespace)) >= 0) {
            return "'" + value;
        }

        return value;
    }

    private boolean isLeadingWhitespace(char character) {
        return Character.isWhitespace(character)
                || Character.isSpaceChar(character)
                || Character.isISOControl(character)
                || Character.getType(character) == Character.FORMAT
                || character == '\uFEFF';
    }
}