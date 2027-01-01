package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class ProductionProfileConfigurationTest {

        @Test
        void deberiaExigirConfiguracionCriticaYDesactivarOpenApiEnPerfilProd()
                        throws IOException {

                Properties properties = new Properties();

                try (InputStream input = new ClassPathResource("application-prod.properties")
                                .getInputStream()) {
                        properties.load(input);
                }

                assertEquals(
                                "jdbc:postgresql://${POSTGRES_HOST}:${POSTGRES_PORT:5432}/${POSTGRES_DB}",
                                properties.getProperty("spring.datasource.url"));
                assertEquals(
                                "${POSTGRES_USER}",
                                properties.getProperty("spring.datasource.username"));
                assertEquals(
                                "${POSTGRES_PASSWORD}",
                                properties.getProperty("spring.datasource.password"));
                assertEquals(
                                "${KEYCLOAK_ISSUER_URI}",
                                properties.getProperty(
                                                "spring.security.oauth2.resourceserver.jwt.issuer-uri"));
                assertEquals(
                                "${JWT_AUDIENCE}",
                                properties.getProperty(
                                                "spring.security.oauth2.resourceserver.jwt.audiences[0]"));
                assertEquals(
                                "${REDIS_HOST}",
                                properties.getProperty("spring.data.redis.host"));
                assertEquals(
                                "POST",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[0].method"));
                assertEquals(
                                "/api/v1/findings/import",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[0].path"));
                assertEquals(
                                "${SECUREFINDINGS_CSV_IMPORT_RATE_LIMIT_MAX_REQUESTS:10}",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[0].max-requests"));
                assertEquals(
                                "${SECUREFINDINGS_CSV_IMPORT_RATE_LIMIT_WINDOW:60s}",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[0].window"));
                assertEquals(
                                "POST",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[1].method"));
                assertEquals(
                                "/api/v1/assets/import",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[1].path"));
                assertEquals(
                                "${SECUREFINDINGS_CSV_IMPORT_RATE_LIMIT_MAX_REQUESTS:10}",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[1].max-requests"));
                assertEquals(
                                "${SECUREFINDINGS_CSV_IMPORT_RATE_LIMIT_WINDOW:60s}",
                                properties.getProperty(
                                                "securefindings.rate-limit.endpoint.rules[1].window"));
                assertEndpointRule(
                                properties,
                                2,
                                "PATCH",
                                "/api/v1/findings/status/bulk");
                assertEndpointRule(
                                properties,
                                3,
                                "PATCH",
                                "/api/v1/findings/due-at/bulk");
                assertEndpointRule(
                                properties,
                                4,
                                "PATCH",
                                "/api/v1/findings/severity/bulk");
                assertEndpointRule(
                                properties,
                                5,
                                "PATCH",
                                "/api/v1/findings/asset/bulk");
                assertEndpointRule(
                                properties,
                                6,
                                "DELETE",
                                "/api/v1/findings/bulk");
                assertEndpointRule(
                                properties,
                                7,
                                "PATCH",
                                "/api/v1/assets/status/bulk");
                List<String> csvExportPaths = List.of(
                                "/api/v1/findings/export",
                                "/api/v1/findings/due-soon/export",
                                "/api/v1/findings/overdue/export",
                                "/api/v1/assets/export",
                                "/api/v1/assets/risk-ranking/export",
                                "/api/v1/organizations/current/audit/export",
                                "/api/v1/organizations/current/audit/assets/export",
                                "/api/v1/assets/{assetId}/audit/export",
                                "/api/v1/organizations/{organizationId}/status-audit/export",
                                "/api/v1/findings/{findingId}/comments/{commentId}/history/export");
                for (int index = 0; index < csvExportPaths.size(); index++) {
                        assertEndpointRule(
                                        properties,
                                        index + 8,
                                        "GET",
                                        csvExportPaths.get(index),
                                        "${SECUREFINDINGS_CSV_EXPORT_RATE_LIMIT_MAX_REQUESTS:20}",
                                        "${SECUREFINDINGS_CSV_EXPORT_RATE_LIMIT_WINDOW:60s}");
                }
                assertEndpointRule(
                                properties,
                                18,
                                "DELETE",
                                "/api/v1/assets/bulk");
                assertEquals(
                                "false",
                                properties.getProperty("springdoc.api-docs.enabled"));
                assertEquals(
                                "false",
                                properties.getProperty("springdoc.swagger-ui.enabled"));
        }

        private static void assertEndpointRule(
                        Properties properties,
                        int index,
                        String method,
                        String path) {
                assertEndpointRule(
                                properties,
                                index,
                                method,
                                path,
                                "${SECUREFINDINGS_BULK_RATE_LIMIT_MAX_REQUESTS:10}",
                                "${SECUREFINDINGS_BULK_RATE_LIMIT_WINDOW:60s}");
        }

        private static void assertEndpointRule(
                        Properties properties,
                        int index,
                        String method,
                        String path,
                        String expectedMaxRequests,
                        String expectedWindow) {

                String prefix = "securefindings.rate-limit.endpoint.rules[" + index + "]";

                assertEquals(method, properties.getProperty(prefix + ".method"));
                assertEquals(path, properties.getProperty(prefix + ".path"));
                assertEquals(
                                expectedMaxRequests,
                                properties.getProperty(prefix + ".max-requests"));
                assertEquals(
                                expectedWindow,
                                properties.getProperty(prefix + ".window"));
        }
}
