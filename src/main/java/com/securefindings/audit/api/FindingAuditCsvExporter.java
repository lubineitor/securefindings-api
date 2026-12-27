package com.securefindings.audit.api;

import java.util.List;

import org.springframework.stereotype.Component;

import com.securefindings.audit.persistence.FindingAuditEntity;

@Component
public class FindingAuditCsvExporter {

    private static final List<String> HEADERS = List.of(
            "id",
            "findingId",
            "action",
            "actor",
            "occurredAt",
            "requestId",
            "previousStatus",
            "newStatus",
            "previousSeverity",
            "newSeverity",
            "previousDueAt",
            "newDueAt",
            "previousAssetId",
            "newAssetId",
            "reason");

    public String toCsv(List<FindingAuditEntity> events) {
        StringBuilder csv = new StringBuilder();
        appendRow(csv, HEADERS);

        for (FindingAuditEntity event : events) {
            appendRow(csv, List.of(
                    event.getId().toString(),
                    event.getFindingId().toString(),
                    event.getAction().name(),
                    event.getActor(),
                    event.getOccurredAt().toString(),
                    event.getRequestId() == null ? "" : event.getRequestId(),
                    event.getPreviousStatus() == null
                            ? ""
                            : event.getPreviousStatus().name(),
                    event.getNewStatus() == null
                            ? ""
                            : event.getNewStatus().name(),
                    event.getPreviousSeverity() == null
                            ? ""
                            : event.getPreviousSeverity().name(),
                    event.getNewSeverity() == null
                            ? ""
                            : event.getNewSeverity().name(),
                    event.getPreviousDueAt() == null
                            ? ""
                            : event.getPreviousDueAt().toString(),
                    event.getNewDueAt() == null
                            ? ""
                            : event.getNewDueAt().toString(),
                    event.getPreviousAssetId() == null
                            ? ""
                            : event.getPreviousAssetId().toString(),
                    event.getNewAssetId() == null
                            ? ""
                            : event.getNewAssetId().toString(),
                    event.getReason() == null ? "" : event.getReason()));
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
        return neutralizeSpreadsheetFormula(value).replace("\"", "\"\"");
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
