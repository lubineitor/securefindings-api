package com.securefindings.audit.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.securefindings.finding.domain.FindingSeverity;

class AuditEventSeverityTest {

    private static final UUID FINDING_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-26T10:00:00Z");

    @Test
    void deberiaCrearUnaTransicionDeSeveridad() {
        AuditEvent event = severityChange(
                FindingSeverity.MEDIUM,
                FindingSeverity.CRITICAL);

        assertEquals(AuditAction.SEVERITY_CHANGED, event.action());
        assertEquals(FindingSeverity.MEDIUM, event.previousSeverity());
        assertEquals(FindingSeverity.CRITICAL, event.newSeverity());
    }

    @Test
    void deberiaRechazarUnaTransicionConLaMismaSeveridad() {
        assertThrows(
                IllegalArgumentException.class,
                () -> severityChange(FindingSeverity.HIGH, FindingSeverity.HIGH));
    }

    @Test
    void deberiaRechazarUnaTransicionSinSeveridadAnterior() {
        assertThrows(
                NullPointerException.class,
                () -> severityChange(null, FindingSeverity.HIGH));
    }

    private AuditEvent severityChange(
            FindingSeverity previousSeverity,
            FindingSeverity newSeverity) {
        return new AuditEvent(
                FINDING_ID,
                ORGANIZATION_ID,
                AuditAction.SEVERITY_CHANGED,
                "analista",
                OCCURRED_AT,
                null,
                null,
                null,
                null,
                previousSeverity,
                newSeverity);
    }
}
