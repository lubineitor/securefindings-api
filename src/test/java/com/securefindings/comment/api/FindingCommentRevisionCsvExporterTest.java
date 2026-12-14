package com.securefindings.comment.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.securefindings.comment.domain.FindingCommentRevision;

class FindingCommentRevisionCsvExporterTest {

    private final FindingCommentRevisionCsvExporter exporter = new FindingCommentRevisionCsvExporter();

    @Test
    void deberiaEscaparComillasYNeutralizarFormulas() {
        UUID revisionId = UUID.fromString(
                "11111111-1111-1111-1111-111111111111");
        UUID commentId = UUID.fromString(
                "22222222-2222-2222-2222-222222222222");
        UUID findingId = UUID.fromString(
                "33333333-3333-3333-3333-333333333333");

        FindingCommentRevision revision = new FindingCommentRevision(
                revisionId,
                commentId,
                findingId,
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                " =1+1",
                "Cambio, \"manual\"",
                "-admin",
                Instant.parse("2026-12-14T10:00:00Z"),
                null);

        String expected = "\"id\",\"commentId\",\"findingId\","
                + "\"previousContent\",\"newContent\",\"editor\","
                + "\"editedAt\",\"requestId\"\r\n"
                + "\"11111111-1111-1111-1111-111111111111\","
                + "\"22222222-2222-2222-2222-222222222222\","
                + "\"33333333-3333-3333-3333-333333333333\","
                + "\"' =1+1\",\"Cambio, \"\"manual\"\"\","
                + "\"'-admin\",\"2026-12-14T10:00:00Z\",\"\"\r\n";

        assertEquals(expected, exporter.toCsv(List.of(revision)));
    }

    @Test
    void deberiaDevolverSoloLaCabeceraCuandoNoHayRevisiones() {
        assertEquals(
                "\"id\",\"commentId\",\"findingId\","
                        + "\"previousContent\",\"newContent\","
                        + "\"editor\",\"editedAt\",\"requestId\"\r\n",
                exporter.toCsv(List.of()));
    }
}