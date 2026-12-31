package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import jakarta.servlet.FilterChain;

class RateLimitFilterTest {

        private static final Instant START = Instant.parse("2026-09-15T00:00:00Z");

        private FilterChain filterChain;
        private RateLimitFilter rateLimitFilter;
        private MutableClock clock;

        @BeforeEach
        void configurarFiltro() {
                filterChain = mock(FilterChain.class);
                rateLimitFilter = createFilter(2);
                SecurityContextHolder.clearContext();
        }

        @AfterEach
        void limpiarContextoDeSeguridad() {
                SecurityContextHolder.clearContext();
        }

        @Test
        void deberiaExponerElEstadoDelLimiteEnRespuestasPermitidas()
                        throws Exception {

                MockHttpServletResponse response = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, response.getStatus());
                assertEquals(
                                "2",
                                response.getHeader("X-RateLimit-Limit"));
                assertEquals(
                                "1",
                                response.getHeader("X-RateLimit-Remaining"));
                assertEquals(
                                String.valueOf(START.plusSeconds(30).getEpochSecond()),
                                response.getHeader("X-RateLimit-Reset"));
        }

        @Test
        void deberiaBloquearLaPeticionQueSuperaElLimite()
                        throws Exception {

                invoke("/api/v1/findings", "10.0.0.1");
                invoke("/api/v1/findings", "10.0.0.1");

                MockHttpServletResponse limitedResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(429, limitedResponse.getStatus());
                assertEquals(
                                "30",
                                limitedResponse.getHeader("Retry-After"));
                assertEquals(
                                "2",
                                limitedResponse.getHeader("X-RateLimit-Limit"));
                assertEquals(
                                "0",
                                limitedResponse.getHeader("X-RateLimit-Remaining"));
                assertEquals(
                                String.valueOf(START.plusSeconds(60).getEpochSecond()),
                                limitedResponse.getHeader("X-RateLimit-Reset"));
                assertTrue(
                                limitedResponse.getContentAsString()
                                                .contains("RATE_LIMIT_EXCEEDED"));

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaReponerGradualmenteLosTokens()
                        throws Exception {

                rateLimitFilter = createFilter(2);

                invoke("/api/v1/findings", "10.0.0.1");
                invoke("/api/v1/findings", "10.0.0.1");

                clock.advance(Duration.ofSeconds(30));

                MockHttpServletResponse refilledResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, refilledResponse.getStatus());
                assertEquals(
                                "0",
                                refilledResponse.getHeader("X-RateLimit-Remaining"));
                assertEquals(
                                String.valueOf(START.plusSeconds(90).getEpochSecond()),
                                refilledResponse.getHeader("X-RateLimit-Reset"));

                MockHttpServletResponse limitedResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(429, limitedResponse.getStatus());
                assertEquals(
                                "30",
                                limitedResponse.getHeader("Retry-After"));
                assertEquals(
                                String.valueOf(START.plusSeconds(90).getEpochSecond()),
                                limitedResponse.getHeader("X-RateLimit-Reset"));

                verify(filterChain, times(3))
                                .doFilter(any(), any());
        }

        @Test
        void noDebeSuperarLaCuotaConPeticionesConcurrentes()
                        throws Exception {

                int maxRequests = 5;
                int totalRequests = 20;
                rateLimitFilter = createFilter(maxRequests);

                ExecutorService executor = Executors.newFixedThreadPool(totalRequests);
                CountDownLatch ready = new CountDownLatch(totalRequests);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Integer>> responses = new ArrayList<>(totalRequests);

                try {
                        for (int i = 0; i < totalRequests; i++) {
                                responses.add(executor.submit(() -> {
                                        ready.countDown();

                                        if (!start.await(10, TimeUnit.SECONDS)) {
                                                throw new IllegalStateException(
                                                                "No se inició la ráfaga concurrente");
                                        }

                                        return invoke(
                                                        "/api/v1/findings",
                                                        "10.0.0.1")
                                                        .getStatus();
                                }));
                        }

                        assertTrue(
                                        ready.await(10, TimeUnit.SECONDS),
                                        "Todas las peticiones deben esperar en la barrera");

                        start.countDown();

                        int allowedRequests = 0;
                        int rejectedRequests = 0;

                        for (Future<Integer> response : responses) {
                                int status = response.get(10, TimeUnit.SECONDS);

                                if (status == 200) {
                                        allowedRequests++;
                                } else if (status == 429) {
                                        rejectedRequests++;
                                } else {
                                        throw new AssertionError(
                                                        "Estado HTTP inesperado: " + status);
                                }
                        }

                        assertEquals(maxRequests, allowedRequests);
                        assertEquals(
                                        totalRequests - maxRequests,
                                        rejectedRequests);

                        verify(filterChain, times(maxRequests))
                                        .doFilter(any(), any());
                } finally {
                        start.countDown();
                        executor.shutdownNow();
                        assertTrue(
                                        executor.awaitTermination(10, TimeUnit.SECONDS),
                                        "El executor debe finalizar");
                }
        }

        @Test
        void deberiaMantenerUnLimiteIndependientePorDireccionIp()
                        throws Exception {

                rateLimitFilter = createFilter(1);

                MockHttpServletResponse firstResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                MockHttpServletResponse repeatedResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                MockHttpServletResponse otherClientResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.2");

                assertEquals(200, firstResponse.getStatus());
                assertEquals(429, repeatedResponse.getStatus());
                assertEquals(200, otherClientResponse.getStatus());

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaMantenerUnLimiteIndependientePorUsuario()
                        throws Exception {

                rateLimitFilter = createFilter(1);

                autenticarComo("analista");

                MockHttpServletResponse firstUserResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                MockHttpServletResponse repeatedUserResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                autenticarComo("administrador");

                MockHttpServletResponse otherUserResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, firstUserResponse.getStatus());
                assertEquals(429, repeatedUserResponse.getStatus());
                assertEquals(200, otherUserResponse.getStatus());

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaSepararLosLimitesPorOrganizacionParaElMismoUsuario()
                        throws Exception {

                rateLimitFilter = createFilter(1);

                autenticarConOrganizacion(
                                "analista",
                                UUID.fromString("00000000-0000-0000-0000-000000000001"));

                MockHttpServletResponse primeraOrganizacion = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                MockHttpServletResponse mismaOrganizacion = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                autenticarConOrganizacion(
                                "analista",
                                UUID.fromString("00000000-0000-0000-0000-000000000002"));

                MockHttpServletResponse segundaOrganizacion = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, primeraOrganizacion.getStatus());
                assertEquals(429, mismaOrganizacion.getStatus());
                assertEquals(200, segundaOrganizacion.getStatus());

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaSepararLasCuotasPorSubjectAunqueCoincidaElNombre()
                        throws Exception {

                rateLimitFilter = createFilter(1);
                String organizationId = "00000000-0000-0000-0000-000000000001";

                autenticarConClaimOrganizacion(
                                "analista",
                                "subject-analista-1",
                                organizationId);

                MockHttpServletResponse primeraIdentidad = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                autenticarConClaimOrganizacion(
                                "analista",
                                "subject-analista-2",
                                organizationId);

                MockHttpServletResponse segundaIdentidad = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, primeraIdentidad.getStatus());
                assertEquals(200, segundaIdentidad.getStatus());

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaConservarLaCuotaSiCambiaElNombreDelMismoSubject()
                        throws Exception {

                rateLimitFilter = createFilter(1);
                String organizationId = "00000000-0000-0000-0000-000000000001";
                String subject = "subject-analista-estable";

                autenticarConClaimOrganizacion(
                                "analista",
                                subject,
                                organizationId);

                MockHttpServletResponse primeraPeticion = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                autenticarConClaimOrganizacion(
                                "analista-renombrado",
                                subject,
                                organizationId);

                MockHttpServletResponse peticionTrasRenombre = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, primeraPeticion.getStatus());
                assertEquals(429, peticionTrasRenombre.getStatus());

                verify(filterChain)
                                .doFilter(any(), any());
        }

        @Test
        void unClaimDeOrganizacionInvalidoNoDebeCrearUnaCuotaNueva()
                        throws Exception {

                rateLimitFilter = createFilter(1);

                autenticarComo("analista");

                MockHttpServletResponse primeraPeticion = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                autenticarConClaimOrganizacion(
                                "analista",
                                "organizacion-invalida");

                MockHttpServletResponse segundaPeticion = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");

                assertEquals(200, primeraPeticion.getStatus());
                assertEquals(429, segundaPeticion.getStatus());

                verify(filterChain)
                                .doFilter(any(), any());
        }

        @Test
        void noDebeAplicarElLimiteAlHealthCheck()
                        throws Exception {

                rateLimitFilter = createFilter(1);

                MockHttpServletResponse firstResponse = invoke(
                                "/api/v1/health",
                                "10.0.0.1");

                MockHttpServletResponse secondResponse = invoke(
                                "/api/v1/health",
                                "10.0.0.1");

                assertEquals(200, firstResponse.getStatus());
                assertEquals(200, secondResponse.getStatus());

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaAplicarUnaCuotaSeparadaPorMetodoYEndpoint()
                        throws Exception {

                RateLimitEndpointProperties endpointProperties = new RateLimitEndpointProperties(
                                List.of(
                                                new RateLimitEndpointRule(
                                                                "POST",
                                                                "/api/v1/findings/import",
                                                                1,
                                                                Duration.ofMinutes(1)),
                                                new RateLimitEndpointRule(
                                                                "POST",
                                                                "/api/v1/assets/import",
                                                                1,
                                                                Duration.ofMinutes(1))));
                rateLimitFilter = createFilter(2, endpointProperties);

                MockHttpServletResponse firstImport = invoke(
                                "POST",
                                "/api/v1/findings/import",
                                "10.0.0.1");
                MockHttpServletResponse repeatedImport = invoke(
                                "POST",
                                "/api/v1/findings/import",
                                "10.0.0.1",
                                "dryRun=true");
                MockHttpServletResponse assetImport = invoke(
                                "POST",
                                "/api/v1/assets/import",
                                "10.0.0.1");
                MockHttpServletResponse globalRequest = invoke(
                                "GET",
                                "/api/v1/findings/import",
                                "10.0.0.1");

                assertEquals(200, firstImport.getStatus());
                assertEquals("1", firstImport.getHeader("X-RateLimit-Limit"));
                assertEquals(429, repeatedImport.getStatus());
                assertEquals("1", repeatedImport.getHeader("X-RateLimit-Limit"));
                assertEquals(200, assetImport.getStatus());
                assertEquals("1", assetImport.getHeader("X-RateLimit-Limit"));
                assertEquals(200, globalRequest.getStatus());
                assertEquals("2", globalRequest.getHeader("X-RateLimit-Limit"));

                verify(filterChain, times(3))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaCompartirLaCuotaDeExportacionEntreIdsDeUnaRutaParametrizada()
                        throws Exception {

                RateLimitEndpointProperties endpointProperties = new RateLimitEndpointProperties(
                                List.of(new RateLimitEndpointRule(
                                                "GET",
                                                "/api/v1/assets/{assetId}/audit/export",
                                                1,
                                                Duration.ofMinutes(1))));
                rateLimitFilter = createFilter(2, endpointProperties);

                MockHttpServletResponse firstAssetExport = invoke(
                                "GET",
                                "/api/v1/assets/00000000-0000-0000-0000-000000000001/audit/export",
                                "10.0.0.1");
                MockHttpServletResponse secondAssetExport = invoke(
                                "GET",
                                "/api/v1/assets/00000000-0000-0000-0000-000000000002/audit/export",
                                "10.0.0.1");
                MockHttpServletResponse globalRequest = invoke(
                                "GET",
                                "/api/v1/assets",
                                "10.0.0.1");

                assertEquals(200, firstAssetExport.getStatus());
                assertEquals("1", firstAssetExport.getHeader("X-RateLimit-Limit"));
                assertEquals(429, secondAssetExport.getStatus());
                assertEquals("1", secondAssetExport.getHeader("X-RateLimit-Limit"));
                assertEquals(200, globalRequest.getStatus());
                assertEquals("2", globalRequest.getHeader("X-RateLimit-Limit"));

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaLimitarElEndpointDeActualizacionMasiva()
                        throws Exception {

                RateLimitEndpointProperties endpointProperties = new RateLimitEndpointProperties(
                                List.of(new RateLimitEndpointRule(
                                                "PATCH",
                                                "/api/v1/findings/status/bulk",
                                                1,
                                                Duration.ofMinutes(1))));
                rateLimitFilter = createFilter(2, endpointProperties);

                MockHttpServletResponse firstBulkRequest = invoke(
                                "PATCH",
                                "/api/v1/findings/status/bulk",
                                "10.0.0.1");
                MockHttpServletResponse repeatedBulkRequest = invoke(
                                "PATCH",
                                "/api/v1/findings/status/bulk",
                                "10.0.0.1");
                MockHttpServletResponse globalRequest = invoke(
                                "GET",
                                "/api/v1/findings/status/bulk",
                                "10.0.0.1");

                assertEquals(200, firstBulkRequest.getStatus());
                assertEquals("1", firstBulkRequest.getHeader("X-RateLimit-Limit"));
                assertEquals(429, repeatedBulkRequest.getStatus());
                assertEquals("1", repeatedBulkRequest.getHeader("X-RateLimit-Limit"));
                assertEquals(200, globalRequest.getStatus());
                assertEquals("2", globalRequest.getHeader("X-RateLimit-Limit"));

                verify(filterChain, times(2))
                                .doFilter(any(), any());
        }

        @Test
        void deberiaEtiquetarMetricasConLaCuotaAplicada()
                        throws Exception {

                RateLimitMetrics metrics = mock(RateLimitMetrics.class);
                RateLimitEndpointProperties endpointProperties = new RateLimitEndpointProperties(
                                List.of(new RateLimitEndpointRule(
                                                "POST",
                                                "/api/v1/findings/import",
                                                2,
                                                Duration.ofMinutes(1))));
                clock = new MutableClock(START);
                rateLimitFilter = new RateLimitFilter(
                                new RateLimitProperties(
                                                2,
                                                Duration.ofMinutes(1),
                                                100_000),
                                clock,
                                null,
                                metrics,
                                endpointProperties);

                invoke(
                                "POST",
                                "/api/v1/findings/import",
                                "10.0.0.1");
                invoke(
                                "POST",
                                "/api/v1/findings/import",
                                "10.0.0.1");
                invoke(
                                "POST",
                                "/api/v1/findings/import",
                                "10.0.0.1");
                invoke(
                                "GET",
                                "/api/v1/findings",
                                "10.0.0.1");

                verify(metrics, times(2)).recordAllowed("POST /api/v1/findings/import");
                verify(metrics).recordRateLimited("POST /api/v1/findings/import");
                verify(metrics).recordAllowed("global");
        }

        private RateLimitFilter createFilter(int maxRequests) {
                return createFilter(maxRequests, 100_000);
        }

        private RateLimitFilter createFilter(
                        int maxRequests,
                        int maxTrackedClients) {

                clock = new MutableClock(START);

                return new RateLimitFilter(
                                new RateLimitProperties(
                                                maxRequests,
                                                Duration.ofMinutes(1),
                                                maxTrackedClients),
                                clock);
        }

        private RateLimitFilter createFilter(
                        int maxRequests,
                        RateLimitEndpointProperties endpointProperties) {

                clock = new MutableClock(START);

                return new RateLimitFilter(
                                new RateLimitProperties(
                                                maxRequests,
                                                Duration.ofMinutes(1),
                                                100_000),
                                clock,
                                null,
                                RateLimitMetrics.NOOP,
                                endpointProperties);
        }

        private MockHttpServletResponse invoke(
                        String path,
                        String remoteAddress)
                        throws Exception {

                return invoke("GET", path, remoteAddress);
        }

        private MockHttpServletResponse invoke(
                        String method,
                        String path,
                        String remoteAddress)
                        throws Exception {

                return invoke(method, path, remoteAddress, null);
        }

        private MockHttpServletResponse invoke(
                        String method,
                        String path,
                        String remoteAddress,
                        String queryString)
                        throws Exception {

                MockHttpServletRequest request = new MockHttpServletRequest();

                request.setMethod(method);
                request.setRequestURI(path);
                request.setRemoteAddr(remoteAddress);
                request.setQueryString(queryString);

                MockHttpServletResponse response = new MockHttpServletResponse();

                rateLimitFilter.doFilter(
                                request,
                                response,
                                filterChain);

                return response;
        }

        private void autenticarConOrganizacion(
                        String username,
                        UUID organizationId) {

                autenticarConClaimOrganizacion(
                                username,
                                organizationId.toString());
        }

        private void autenticarConClaimOrganizacion(
                        String username,
                        String organizationClaim) {

                autenticarConClaimOrganizacion(
                                username,
                                username,
                                organizationClaim);
        }

        private void autenticarConClaimOrganizacion(
                        String username,
                        String subject,
                        String organizationClaim) {

                Jwt jwt = Jwt.withTokenValue("token-de-prueba-" + organizationClaim + "-" + subject)
                                .header("alg", "none")
                                .subject(subject)
                                .claim("iss", "https://issuer.example.test/realms/securefindings")
                                .claim("preferred_username", username)
                                .claim("organization_id", organizationClaim)
                                .issuedAt(START.minusSeconds(60))
                                .expiresAt(START.plusSeconds(300))
                                .build();

                SecurityContextHolder.getContext()
                                .setAuthentication(new JwtAuthenticationToken(
                                                jwt,
                                                List.of(),
                                                username));
        }

        private void autenticarComo(String username) {
                SecurityContextHolder.getContext()
                                .setAuthentication(
                                                new TestingAuthenticationToken(
                                                                username,
                                                                "credentials",
                                                                "ROLE_ANALYST"));
        }

        private static final class MutableClock extends Clock {

                private final AtomicReference<Instant> currentInstant;
                private final ZoneId zone;

                private MutableClock(Instant initialInstant) {
                        this(new AtomicReference<>(initialInstant), ZoneOffset.UTC);
                }

                private MutableClock(
                                AtomicReference<Instant> currentInstant,
                                ZoneId zone) {

                        this.currentInstant = currentInstant;
                        this.zone = zone;
                }

                private void advance(Duration duration) {
                        currentInstant.updateAndGet(instant -> instant.plus(duration));
                }

                @Override
                public ZoneId getZone() {
                        return zone;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                        return new MutableClock(currentInstant, zone);
                }

                @Override
                public Instant instant() {
                        return currentInstant.get();
                }
        }

        @Test
        void deberiaRechazarUnMaximoDeClientesNoPositivo() {
                assertThrows(
                                IllegalArgumentException.class,
                                () -> new RateLimitProperties(
                                                1,
                                                Duration.ofMinutes(1),
                                                0));
        }

        @Test
        void deberiaRechazarClientesNuevosAlAlcanzarElMaximoDeCuotas()
                        throws Exception {

                rateLimitFilter = createFilter(1, 1);

                MockHttpServletResponse firstResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.1");
                MockHttpServletResponse capacityResponse = invoke(
                                "/api/v1/findings",
                                "10.0.0.2");

                assertEquals(200, firstResponse.getStatus());
                assertEquals(429, capacityResponse.getStatus());
                assertEquals("1", capacityResponse.getHeader("X-RateLimit-Limit"));
                assertEquals("0", capacityResponse.getHeader("X-RateLimit-Remaining"));
                assertEquals("60", capacityResponse.getHeader("Retry-After"));
                assertTrue(capacityResponse.getContentAsString()
                                .contains("RATE_LIMIT_EXCEEDED"));

                verify(filterChain, times(1)).doFilter(any(), any());
        }

        @Test
        void deberiaLiberarCuotasVencidasAlLimpiarElMapa()
                        throws Exception {

                rateLimitFilter = createFilter(1, 1);

                assertEquals(
                                200,
                                invoke("/api/v1/findings", "10.0.0.1").getStatus());

                clock.advance(Duration.ofMinutes(1));

                for (int attempt = 0; attempt < 999; attempt++) {
                        assertEquals(
                                        429,
                                        invoke("/api/v1/findings", "10.0.0.2").getStatus());
                }

                assertEquals(
                                200,
                                invoke("/api/v1/findings", "10.0.0.3").getStatus());

                verify(filterChain, times(2)).doFilter(any(), any());
        }
}
