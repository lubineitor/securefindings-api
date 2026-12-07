package com.securefindings.asset.api;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;

@Component
public class AssetCsvParser {

    public static final int MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
    public static final int MAX_ROWS = 1_000;

    private static final List<String> EXPECTED_HEADERS = List.of(
            "name",
            "identifier",
            "type",
            "environment",
            "criticality");

    public ParseResult parse(byte[] csvBytes) {
        if (csvBytes == null || csvBytes.length == 0) {
            return invalidFile(1, "file", "El fichero CSV está vacío");
        }

        if (csvBytes.length > MAX_FILE_SIZE_BYTES) {
            return invalidFile(1, "file", "El fichero CSV supera el tamaño máximo de 5 MiB");
        }

        String csv;

        try {
            CharBuffer decoded = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(csvBytes));

            csv = decoded.toString();
        } catch (CharacterCodingException exception) {
            return invalidFile(1, "file", "El fichero debe estar codificado en UTF-8");
        }

        if (csv.startsWith("\uFEFF")) {
            csv = csv.substring(1);
        }

        List<RawRow> rawRows;

        try {
            rawRows = parseRecords(csv);
        } catch (MalformedCsvException exception) {
            return invalidFile(
                    exception.rowNumber(),
                    "file",
                    exception.getMessage());
        }

        if (rawRows.isEmpty()) {
            return invalidFile(1, "file", "El fichero CSV no contiene una cabecera");
        }

        List<String> headers = rawRows.get(0)
                .fields()
                .stream()
                .map(value -> value == null ? "" : value.trim())
                .toList();

        if (!EXPECTED_HEADERS.equals(headers)) {
            return invalidFile(
                    rawRows.get(0).rowNumber(),
                    "header",
                    "La cabecera debe ser exactamente: name,identifier,type,environment,criticality");
        }

        List<ParsedRow> parsedRows = new ArrayList<>();
        List<AssetCsvImportResponse.RowError> errors = new ArrayList<>();
        int dataRowCount = 0;

        for (int index = 1; index < rawRows.size(); index++) {
            RawRow rawRow = rawRows.get(index);

            if (rawRow.fields().stream()
                    .allMatch(value -> value == null || value.isBlank())) {
                continue;
            }

            dataRowCount++;

            if (dataRowCount > MAX_ROWS) {
                errors.add(error(
                        rawRow.rowNumber(),
                        "file",
                        "El fichero no puede contener más de 1.000 filas de datos"));
                break;
            }

            if (rawRow.fields().size() != EXPECTED_HEADERS.size()) {
                errors.add(error(
                        rawRow.rowNumber(),
                        "columns",
                        "La fila debe contener exactamente 5 columnas"));
                continue;
            }

            int errorsBeforeRow = errors.size();
            List<String> fields = rawRow.fields();

            String name = fields.get(0).trim();
            String identifier = fields.get(1).trim();
            String rawType = fields.get(2).trim();
            String rawEnvironment = fields.get(3).trim();
            String rawCriticality = fields.get(4).trim();

            if (name.isBlank()) {
                errors.add(error(
                        rawRow.rowNumber(),
                        "name",
                        "El nombre del activo es obligatorio"));
            } else if (name.length() > 150) {
                errors.add(error(
                        rawRow.rowNumber(),
                        "name",
                        "El nombre del activo no puede superar los 150 caracteres"));
            }

            if (identifier.isBlank()) {
                errors.add(error(
                        rawRow.rowNumber(),
                        "identifier",
                        "El identificador del activo es obligatorio"));
            } else if (identifier.length() > 255) {
                errors.add(error(
                        rawRow.rowNumber(),
                        "identifier",
                        "El identificador del activo no puede superar los 255 caracteres"));
            }

            AssetType type = parseEnum(
                    AssetType.class,
                    rawType,
                    rawRow.rowNumber(),
                    "type",
                    "El tipo debe ser uno de: " + enumValues(AssetType.values()),
                    errors);

            AssetEnvironment environment = parseEnum(
                    AssetEnvironment.class,
                    rawEnvironment,
                    rawRow.rowNumber(),
                    "environment",
                    "El entorno debe ser uno de: " + enumValues(AssetEnvironment.values()),
                    errors);

            AssetCriticality criticality = parseEnum(
                    AssetCriticality.class,
                    rawCriticality,
                    rawRow.rowNumber(),
                    "criticality",
                    "La criticidad debe ser una de: " + enumValues(AssetCriticality.values()),
                    errors);

            if (errors.size() == errorsBeforeRow) {
                parsedRows.add(new ParsedRow(
                        rawRow.rowNumber(),
                        name,
                        identifier,
                        type,
                        environment,
                        criticality));
            }
        }

        if (dataRowCount == 0 && errors.isEmpty()) {
            errors.add(error(
                    rawRows.get(0).rowNumber() + 1,
                    "file",
                    "El fichero CSV debe contener al menos una fila de datos"));
        }

        return new ParseResult(parsedRows, errors);
    }

    private <E extends Enum<E>> E parseEnum(
            Class<E> enumType,
            String value,
            int rowNumber,
            String field,
            String message,
            List<AssetCsvImportResponse.RowError> errors) {

        try {
            return Enum.valueOf(enumType, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            errors.add(error(rowNumber, field, message));
            return null;
        }
    }

    private String enumValues(Enum<?>[] values) {
        StringBuilder result = new StringBuilder();

        for (int index = 0; index < values.length; index++) {
            Enum<?> value = values[index];

            if (value == null) {
                continue;
            }

            if (result.length() > 0) {
                result.append(", ");
            }

            result.append(value.name());
        }

        return result.toString();
    }

    private List<RawRow> parseRecords(String csv)
            throws MalformedCsvException {

        List<RawRow> rows = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();

        boolean insideQuotes = false;
        boolean quoteClosed = false;
        int lineNumber = 1;
        int rowStartLine = 1;

        for (int index = 0; index < csv.length(); index++) {
            char character = csv.charAt(index);

            if (insideQuotes) {
                if (character == '"') {
                    if (index + 1 < csv.length()
                            && csv.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        insideQuotes = false;
                        quoteClosed = true;
                    }
                } else if (isLineBreak(character)) {
                    field.append('\n');

                    if (character == '\r'
                            && index + 1 < csv.length()
                            && csv.charAt(index + 1) == '\n') {
                        index++;
                    }

                    lineNumber++;
                } else {
                    field.append(character);
                }

                continue;
            }

            if (quoteClosed) {
                if (character == ',') {
                    fields.add(field.toString());
                    field.setLength(0);
                    quoteClosed = false;
                    continue;
                }

                if (isLineBreak(character)) {
                    fields.add(field.toString());
                    rows.add(new RawRow(rowStartLine, List.copyOf(fields)));

                    fields.clear();
                    field.setLength(0);
                    quoteClosed = false;

                    if (character == '\r'
                            && index + 1 < csv.length()
                            && csv.charAt(index + 1) == '\n') {
                        index++;
                    }

                    lineNumber++;
                    rowStartLine = lineNumber;
                    continue;
                }

                if (character == ' ' || character == '\t') {
                    continue;
                }

                throw new MalformedCsvException(
                        lineNumber,
                        "Hay contenido no válido después de un campo entre comillas");
            }

            if (character == '"') {
                if (field.length() > 0) {
                    throw new MalformedCsvException(
                            lineNumber,
                            "Las comillas dentro de un campo deben estar escapadas");
                }

                insideQuotes = true;
                continue;
            }

            if (character == ',') {
                fields.add(field.toString());
                field.setLength(0);
                continue;
            }

            if (isLineBreak(character)) {
                fields.add(field.toString());
                rows.add(new RawRow(rowStartLine, List.copyOf(fields)));

                fields.clear();
                field.setLength(0);

                if (character == '\r'
                        && index + 1 < csv.length()
                        && csv.charAt(index + 1) == '\n') {
                    index++;
                }

                lineNumber++;
                rowStartLine = lineNumber;
                continue;
            }

            field.append(character);
        }

        if (insideQuotes) {
            throw new MalformedCsvException(
                    rowStartLine,
                    "Hay un campo entre comillas que no se ha cerrado");
        }

        if (quoteClosed || field.length() > 0 || !fields.isEmpty()) {
            fields.add(field.toString());
            rows.add(new RawRow(rowStartLine, List.copyOf(fields)));
        }

        return rows;
    }

    private boolean isLineBreak(char character) {
        return character == '\r' || character == '\n';
    }

    private ParseResult invalidFile(
            int rowNumber,
            String field,
            String message) {

        return new ParseResult(
                List.of(),
                List.of(error(rowNumber, field, message)));
    }

    private AssetCsvImportResponse.RowError error(
            int rowNumber,
            String field,
            String message) {

        return new AssetCsvImportResponse.RowError(
                rowNumber,
                field,
                message);
    }

    public record ParsedRow(
            int rowNumber,
            String name,
            String identifier,
            AssetType type,
            AssetEnvironment environment,
            AssetCriticality criticality) {
    }

    public record ParseResult(
            List<ParsedRow> rows,
            List<AssetCsvImportResponse.RowError> errors) {

        public ParseResult {
            rows = List.copyOf(rows);
            errors = List.copyOf(errors);
        }
    }

    private record RawRow(
            int rowNumber,
            List<String> fields) {
    }

    private static final class MalformedCsvException extends Exception {

        private final int rowNumber;

        private MalformedCsvException(
                int rowNumber,
                String message) {
            super(message);
            this.rowNumber = rowNumber;
        }

        private int rowNumber() {
            return rowNumber;
        }
    }
}