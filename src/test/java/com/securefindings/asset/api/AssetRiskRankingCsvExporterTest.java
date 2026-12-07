package com.securefindings.asset.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.securefindings.asset.domain.AssetCriticality;

class AssetRiskRankingCsvExporterTest {

    private final AssetRiskRankingCsvExporter exporter = new AssetRiskRankingCsvExporter();

    @Test
    void deberiaGenerarCsvYEscaparComasYComillas() {
        AssetRiskRankingItemResponse item = new AssetRiskRankingItemResponse(
                1L,
                UUID.fromString("22222222-2222-2222-2222-222222222222"),
                "API, \"pagos\"",
                "https://payments.example.test",
                AssetCriticality.CRITICAL,
                4L,
                2L,
                1L,
                1L,
                0L);

        String expected = "\"position\",\"assetId\",\"assetName\",\"assetIdentifier\",\"criticality\",\"openFindingCount\",\"criticalFindingCount\",\"highFindingCount\",\"mediumFindingCount\",\"lowFindingCount\"\r\n"
                + "\"1\",\"22222222-2222-2222-2222-222222222222\",\"API, \"\"pagos\"\"\",\"https://payments.example.test\",\"CRITICAL\",\"4\",\"2\",\"1\",\"1\",\"0\"\r\n";

        assertEquals(expected, exporter.toCsv(List.of(item)));
    }

    @Test
    void deberiaNeutralizarValoresQuePodrianEjecutarseComoFormulas() {
        AssetRiskRankingItemResponse item = new AssetRiskRankingItemResponse(
                1L,
                UUID.fromString("22222222-2222-2222-2222-222222222222"),
                "=1+1",
                "@SUM(1,1)",
                AssetCriticality.HIGH,
                1L,
                0L,
                1L,
                0L,
                0L);

        String csv = exporter.toCsv(List.of(item));

        assertTrue(csv.contains("\"'=1+1\""));
        assertTrue(csv.contains("\"'@SUM(1,1)\""));
    }

    @Test
    void deberiaDevolverLaCabeceraCuandoNoHayResultados() {
        assertEquals(
                "\"position\",\"assetId\",\"assetName\",\"assetIdentifier\",\"criticality\",\"openFindingCount\",\"criticalFindingCount\",\"highFindingCount\",\"mediumFindingCount\",\"lowFindingCount\"\r\n",
                exporter.toCsv(List.of()));
    }
}