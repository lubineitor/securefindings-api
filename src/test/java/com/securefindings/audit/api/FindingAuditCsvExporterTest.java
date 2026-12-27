package com.securefindings.audit.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.securefindings.audit.domain.AuditAction;
import com.securefindings.audit.persistence.FindingAuditEntity;

class FindingAuditCsvExporterTest {

        private static final UUID ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        private final FindingAuditCsvExporter exporter = new FindingAuditCsvExporter();

        @Test
        void deberiaEscaparComasYComillasEnLosValores() {
                FindingAuditEntity event = new FindingAuditEntity(
                                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                                UUID.fromString("22222222-2222-2222-2222-222222222222"),
                                ORGANIZATION_ID,
                                AuditAction.UPDATED,
                                "usuario, \"externo\"",
                                Instant.parse("2026-10-10T08:00:00Z"),
                                "audit-request-123");

                String csv = exporter.toCsv(List.of(event));

                String expected = "\"id\",\"findingId\",\"action\",\"actor\",\"occurredAt\",\"requestId\",\"previousStatus\",\"newStatus\",\"previousSeverity\",\"newSeverity\",\"previousDueAt\",\"newDueAt\",\"previousAssetId\",\"newAssetId\",\"reason\"\r\n"
                                + "\"11111111-1111-1111-1111-111111111111\","
                                + "\"22222222-2222-2222-2222-222222222222\","
                                + "\"UPDATED\","
                                + "\"usuario, \"\"externo\"\"\","
                                + "\"2026-10-10T08:00:00Z\","
                                + "\"audit-request-123\",\"\",\"\",\"\",\"\",\"\",\"\",\"\",\"\",\"\"\r\n";

                assertEquals(expected, csv);
        }

        @Test
        void deberiaNeutralizarValoresQuePodrianEjecutarseComoFormulas() {
                FindingAuditEntity event = new FindingAuditEntity(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                ORGANIZATION_ID,
                                AuditAction.UPDATED,
                                "=1+1",
                                Instant.parse("2026-10-10T08:00:00Z"),
                                "audit-request-123");

                String csv = exporter.toCsv(List.of(event));

                assertTrue(csv.contains("\"'=1+1\""));
        }

        @Test
        void deberiaDejarRequestIdVacioCuandoEsNulo() {
                FindingAuditEntity event = new FindingAuditEntity(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                ORGANIZATION_ID,
                                AuditAction.CREATED,
                                "analista",
                                Instant.parse("2026-10-10T08:00:00Z"),
                                null);

                String csv = exporter.toCsv(List.of(event));

                assertTrue(csv.endsWith("\"\"\r\n"));
        }

        @Test
        void deberiaDevolverLaCabeceraCuandoNoHayEventos() {
                assertEquals(
                                "\"id\",\"findingId\",\"action\",\"actor\",\"occurredAt\",\"requestId\",\"previousStatus\",\"newStatus\",\"previousSeverity\",\"newSeverity\",\"previousDueAt\",\"newDueAt\",\"previousAssetId\",\"newAssetId\",\"reason\"\r\n",
                                exporter.toCsv(List.of()));
        }

        @Test
        void deberiaExportarLosEstadosDeUnaTransicion() {
                FindingAuditEntity event = new FindingAuditEntity(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                ORGANIZATION_ID,
                                AuditAction.STATUS_CHANGED,
                                "analista",
                                Instant.parse("2026-11-27T10:00:00Z"),
                                "status-request-1",
                                com.securefindings.finding.domain.FindingStatus.OPEN,
                                com.securefindings.finding.domain.FindingStatus.IN_PROGRESS,
                                "Motivo registrado para esta transición");

                String csv = exporter.toCsv(List.of(event));

                assertTrue(csv.contains(
                                "\"STATUS_CHANGED\",\"analista\",\"2026-11-27T10:00:00Z\","
                                                + "\"status-request-1\",\"OPEN\",\"IN_PROGRESS\","
                                                + "\"\",\"\",\"\",\"\",\"\",\"\",\"Motivo registrado para esta transición\""));
        }

        @Test
        void deberiaExportarLasSeveridadesDeUnaTransicion() {
                FindingAuditEntity event = new FindingAuditEntity(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                ORGANIZATION_ID,
                                AuditAction.SEVERITY_CHANGED,
                                "analista",
                                Instant.parse("2026-12-26T10:00:00Z"),
                                "severity-request-1",
                                null,
                                null,
                                null,
                                com.securefindings.finding.domain.FindingSeverity.MEDIUM,
                                com.securefindings.finding.domain.FindingSeverity.CRITICAL);

                String csv = exporter.toCsv(List.of(event));

                assertTrue(csv.contains(
                                "\"SEVERITY_CHANGED\",\"analista\",\"2026-12-26T10:00:00Z\","
                                                + "\"severity-request-1\",\"\",\"\",\"MEDIUM\",\"CRITICAL\",\"\",\"\",\"\",\"\",\"\""));
        }

        @Test
        void deberiaExportarElCambioDeFechaLimite() {
                FindingAuditEntity event = new FindingAuditEntity(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                ORGANIZATION_ID,
                                AuditAction.DUE_DATE_CHANGED,
                                "analista",
                                Instant.parse("2026-12-26T10:00:00Z"),
                                "due-date-request-1",
                                null,
                                null,
                                null,
                                null,
                                null,
                                Instant.parse("2026-12-01T09:00:00Z"),
                                null);

                String csv = exporter.toCsv(List.of(event));

                assertTrue(csv.contains(
                                "\"DUE_DATE_CHANGED\",\"analista\",\"2026-12-26T10:00:00Z\","
                                                + "\"due-date-request-1\",\"\",\"\",\"\",\"\","
                                                + "\"2026-12-01T09:00:00Z\",\"\",\"\",\"\",\"\""));
        }
}
