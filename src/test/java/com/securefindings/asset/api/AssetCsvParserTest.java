package com.securefindings.asset.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetType;

class AssetCsvParserTest {

    private static final String CSV_HEADER = "name,identifier,type,environment,criticality\r\n";

    private final AssetCsvParser parser = new AssetCsvParser();

    @Test
    void deberiaLeerComasYComillasEscapadas() {
        String csv = CSV_HEADER
                + "\"API, \"\"pagos\"\"\",payments-prod,API,PRODUCTION,HIGH\r\n";

        AssetCsvParser.ParseResult result = parser.parse(
                csv.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.errors().isEmpty());
        assertEquals(1, result.rows().size());

        AssetCsvParser.ParsedRow row = result.rows().get(0);

        assertEquals("API, \"pagos\"", row.name());
        assertEquals("payments-prod", row.identifier());
        assertEquals(AssetType.API, row.type());
        assertEquals(AssetEnvironment.PRODUCTION, row.environment());
        assertEquals(AssetCriticality.HIGH, row.criticality());
    }

    @Test
    void deberiaAceptarValoresDeEnumeracionSinDistinguirMayusculas() {
        String csv = CSV_HEADER
                + "Servicio,payments-api,api,production,high\r\n";

        AssetCsvParser.ParseResult result = parser.parse(
                csv.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.errors().isEmpty());
        assertEquals(1, result.rows().size());
        assertEquals(AssetType.API, result.rows().get(0).type());
        assertEquals(AssetEnvironment.PRODUCTION, result.rows().get(0).environment());
        assertEquals(AssetCriticality.HIGH, result.rows().get(0).criticality());
    }

    @Test
    void deberiaDevolverErroresParaLosCamposInvalidos() {
        String csv = CSV_HEADER
                + ", ,UNKNOWN,UNKNOWN,UNKNOWN\r\n";

        AssetCsvParser.ParseResult result = parser.parse(
                csv.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.rows().isEmpty());
        assertEquals(5, result.errors().size());

        assertTrue(result.errors().stream()
                .anyMatch(error -> error.field().equals("name")));
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.field().equals("identifier")));
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.field().equals("type")));
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.field().equals("environment")));
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.field().equals("criticality")));
        assertTrue(result.errors().stream()
                .allMatch(error -> error.rowNumber() == 2));
    }

    @Test
    void deberiaRechazarUnaCabeceraIncorrecta() {
        String csv = "identifier,name,type,environment,criticality\r\n"
                + "payments-prod,API,API,PRODUCTION,HIGH\r\n";

        AssetCsvParser.ParseResult result = parser.parse(
                csv.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.rows().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals("header", result.errors().get(0).field());
    }

    @Test
    void deberiaRechazarUnaFilaConNumeroIncorrectoDeColumnas() {
        String csv = CSV_HEADER
                + "API,payments-prod,API,PRODUCTION\r\n";

        AssetCsvParser.ParseResult result = parser.parse(
                csv.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.rows().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals("columns", result.errors().get(0).field());
        assertEquals(2, result.errors().get(0).rowNumber());
    }

    @Test
    void deberiaRechazarUnCampoEntreComillasSinCerrar() {
        String csv = CSV_HEADER
                + "\"API,payments-prod,API,PRODUCTION,HIGH\r\n";

        AssetCsvParser.ParseResult result = parser.parse(
                csv.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.rows().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals("file", result.errors().get(0).field());
    }

    @Test
    void deberiaRechazarUnFicheroSinFilasDeDatos() {
        AssetCsvParser.ParseResult result = parser.parse(
                CSV_HEADER.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.rows().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals("file", result.errors().get(0).field());
    }

    @Test
    void deberiaRechazarMasDeMilFilas() {
        StringBuilder csv = new StringBuilder(CSV_HEADER);

        for (int index = 0; index <= AssetCsvParser.MAX_ROWS; index++) {
            csv.append("Servicio ")
                    .append(index)
                    .append(",service-")
                    .append(index)
                    .append(",APPLICATION,PRODUCTION,MEDIUM\r\n");
        }

        AssetCsvParser.ParseResult result = parser.parse(
                csv.toString().getBytes(StandardCharsets.UTF_8));

        assertFalse(result.errors().isEmpty());
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.field().equals("file")));
    }

    @Test
    void deberiaRechazarUnFicheroMayorDeCincoMib() {
        byte[] csv = new byte[AssetCsvParser.MAX_FILE_SIZE_BYTES + 1];

        AssetCsvParser.ParseResult result = parser.parse(csv);

        assertTrue(result.rows().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals("file", result.errors().get(0).field());
    }

    @Test
    void deberiaRechazarUtf8Malformado() {
        byte[] csv = new byte[] {
                (byte) 0xC3,
                (byte) 0x28
        };

        AssetCsvParser.ParseResult result = parser.parse(csv);

        assertTrue(result.rows().isEmpty());
        assertEquals(1, result.errors().size());
        assertEquals("file", result.errors().get(0).field());
    }
}