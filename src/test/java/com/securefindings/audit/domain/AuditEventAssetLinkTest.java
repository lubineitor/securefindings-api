package com.securefindings.audit.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class AuditEventAssetLinkTest {

    private static final UUID FINDING_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");
    private static final UUID ASSET_ID = UUID.fromString(
            "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-27T10:00:00Z");

    @Test
    void deberiaPermitirAsociarUnActivo() {
        AuditEvent event = assetLinkChange(null, ASSET_ID);

        assertEquals(AuditAction.ASSET_LINK_CHANGED, event.action());
        assertNull(event.previousAssetId());
        assertEquals(ASSET_ID, event.newAssetId());
    }

    @Test
    void deberiaPermitirDesvincularUnActivo() {
        AuditEvent event = assetLinkChange(ASSET_ID, null);

        assertEquals(ASSET_ID, event.previousAssetId());
        assertNull(event.newAssetId());
    }

    @Test
    void deberiaRechazarUnaAsociacionSinCambios() {
        assertThrows(
                IllegalArgumentException.class,
                () -> assetLinkChange(ASSET_ID, ASSET_ID));
    }

    @Test
    void deberiaRechazarUnaTransicionDeActivoConOtraTransicion() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditEvent(
                        FINDING_ID,
                        ORGANIZATION_ID,
                        AuditAction.ASSET_LINK_CHANGED,
                        "analista",
                        OCCURRED_AT,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        OCCURRED_AT,
                        null,
                        null,
                        ASSET_ID));
    }

    private AuditEvent assetLinkChange(UUID previousAssetId, UUID newAssetId) {
        return new AuditEvent(
                FINDING_ID,
                ORGANIZATION_ID,
                AuditAction.ASSET_LINK_CHANGED,
                "analista",
                OCCURRED_AT,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                previousAssetId,
                newAssetId);
    }
}
