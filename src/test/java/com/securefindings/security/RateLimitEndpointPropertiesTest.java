package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

class RateLimitEndpointPropertiesTest {

        @Test
        void deberiaBuscarPorMetodoYRutaExactos() {
                RateLimitEndpointRule rule = new RateLimitEndpointRule(
                                "post",
                                "/api/v1/findings/import",
                                10,
                                Duration.ofMinutes(1));
                RateLimitEndpointProperties properties = new RateLimitEndpointProperties(
                                List.of(rule));

                assertEquals(
                                rule,
                                properties.findRule(
                                                "POST",
                                                "/api/v1/findings/import").orElseThrow());
                assertTrue(properties.findRule(
                                "GET",
                                "/api/v1/findings/import").isEmpty());
                assertTrue(properties.findRule(
                                "POST",
                                "/api/v1/findings/import/child").isEmpty());
        }

        @Test
        void deberiaBuscarPorMetodoYRutaConSegmentosParametrizados() {
                RateLimitEndpointRule rule = new RateLimitEndpointRule(
                                "GET",
                                "/api/v1/assets/{assetId}/audit/export",
                                20,
                                Duration.ofMinutes(1));
                RateLimitEndpointProperties properties = new RateLimitEndpointProperties(
                                List.of(rule));

                assertEquals(
                                rule,
                                properties.findRule(
                                                "GET",
                                                "/api/v1/assets/00000000-0000-0000-0000-000000000001/audit/export")
                                                .orElseThrow());
                assertTrue(properties.findRule(
                                "POST",
                                "/api/v1/assets/00000000-0000-0000-0000-000000000001/audit/export")
                                .isEmpty());
                assertTrue(properties.findRule(
                                "GET",
                                "/api/v1/assets//audit/export").isEmpty());
                assertTrue(properties.findRule(
                                "GET",
                                "/api/v1/assets/00000000-0000-0000-0000-000000000001/audit/export/extra")
                                .isEmpty());
        }

        @Test
        void deberiaRechazarVariablesDeRutaMalformadas() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> new RateLimitEndpointRule(
                                                "GET",
                                                "/api/v1/assets/{asset-id}/audit/export",
                                                20,
                                                Duration.ofMinutes(1)));
        }

        @Test
        void deberiaRechazarRutasConComodines() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> new RateLimitEndpointRule(
                                                "POST",
                                                "/api/v1/findings/*",
                                                10,
                                                Duration.ofMinutes(1)));
        }

        @Test
        void deberiaRechazarReglasDuplicadas() {
                RateLimitEndpointRule rule = new RateLimitEndpointRule(
                                "POST",
                                "/api/v1/findings/import",
                                10,
                                Duration.ofMinutes(1));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> new RateLimitEndpointProperties(
                                                List.of(rule, rule)));
        }
}
