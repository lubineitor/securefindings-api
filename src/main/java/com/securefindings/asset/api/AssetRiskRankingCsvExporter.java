package com.securefindings.asset.api;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class AssetRiskRankingCsvExporter {

    private static final List<String> HEADERS = List.of(
            "position",
            "assetId",
            "assetName",
            "assetIdentifier",
            "criticality",
            "openFindingCount",
            "criticalFindingCount",
            "highFindingCount",
            "mediumFindingCount",
            "lowFindingCount");

    public String toCsv(List<AssetRiskRankingItemResponse> items) {
        StringBuilder csv = new StringBuilder();
        appendRow(csv, HEADERS);

        for (AssetRiskRankingItemResponse item : items) {
            appendRow(csv, List.of(
                    Long.toString(item.position()),
                    item.assetId().toString(),
                    item.assetName(),
                    item.assetIdentifier(),
                    item.criticality().name(),
                    Long.toString(item.openFindingCount()),
                    Long.toString(item.criticalFindingCount()),
                    Long.toString(item.highFindingCount()),
                    Long.toString(item.mediumFindingCount()),
                    Long.toString(item.lowFindingCount())));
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