package com.securefindings.audit.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class AuditEventDueDateTest {

    private static final UUID FINDING_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant DUE_AT = Instant.parse("2026-12-01T09:00:00Z");

    @Test
    void deberiaPermitirAsignarUnaFechaLimite() {
        AuditEvent event = dueDateChange(null, DUE_AT);

        assertEquals(AuditAction.DUE_DATE_CHANGED, event.action());
        assertNull(event.previousDueAt());
        assertEquals(DUE_AT, event.newDueAt());
    }

    @Test
    void deberiaPermitirEliminarUnaFechaLimite() {
        AuditEvent event = dueDateChange(DUE_AT, null);

        assertEquals(DUE_AT, event.previousDueAt());
        assertNull(event.newDueAt());
    }

    @Test
    void deberiaRechazarUnaFechaLimiteSinCambios() {
        assertThrows(
                IllegalArgumentException.class,
                () -> dueDateChange(DUE_AT, DUE_AT));
    }

    private AuditEvent dueDateChange(Instant previousDueAt, Instant newDueAt) {
        return new AuditEvent(
                FINDING_ID,
                ORGANIZATION_ID,
                AuditAction.DUE_DATE_CHANGED,
                "analista",
                OCCURRED_AT,
                null,
                null,
                null,
                null,
                null,
                null,
                previousDueAt,
                newDueAt);
    }
}
