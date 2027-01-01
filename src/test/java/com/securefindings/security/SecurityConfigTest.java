package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import com.securefindings.health.HealthController;

@WebMvcTest(controllers = HealthController.class)
@Import(SecurityConfig.class)
@TestPropertySource(
                properties = "securefindings.cors.allowed-origins=http://localhost:5173")
class SecurityConfigTest {

        @Autowired
        private WebApplicationContext context;

        private MockMvc mockMvc;

        @BeforeEach
        void configurarMockMvc() {
                mockMvc = MockMvcBuilders
                                .webAppContextSetup(context)
                                .apply(springSecurity())
                                .build();
        }

        @Test
        void deberiaPermitirAccesoAlHealthSinAutenticacion() throws Exception {
                mockMvc.perform(get("/api/v1/health"))
                                .andExpect(status().isOk());
        }

        @Test
        void deberiaAceptarPreflightDesdeOrigenConfigurado() throws Exception {
                String origin = "http://localhost:5173";

                mockMvc.perform(options("/api/v1/findings")
                                .header(HttpHeaders.ORIGIN, origin)
                                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                                .header(
                                                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                                "authorization,content-type,x-request-id"))
                                .andExpect(status().isOk())
                                .andExpect(header().string(
                                                HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                                                origin))
                                .andExpect(header().doesNotExist(
                                                HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        }

        @Test
        void deberiaRechazarPreflightDesdeOrigenNoConfigurado() throws Exception {
                mockMvc.perform(options("/api/v1/findings")
                                .header(HttpHeaders.ORIGIN, "https://origen-no-autorizado.example")
                                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                                .andExpect(status().isForbidden())
                                .andExpect(header().doesNotExist(
                                                HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        }

        @Test
        void deberiaRechazarElOrigenComodinEnLaConfiguracionCors() {
                SecurityConfig securityConfig = new SecurityConfig();

                assertThrows(
                                IllegalArgumentException.class,
                                () -> securityConfig.corsConfigurationSource("*"));
        }

        @Test
        void deberiaExponerLasCabecerasDeRateLimitEnCors() {
                SecurityConfig securityConfig = new SecurityConfig();
                CorsConfigurationSource source = securityConfig
                                .corsConfigurationSource("http://localhost:5173");
                CorsConfiguration cors = source.getCorsConfiguration(
                                new MockHttpServletRequest(
                                                "GET",
                                                "/api/v1/findings"));

                assertNotNull(cors);
                assertEquals(
                                List.of(
                                                "X-Request-ID",
                                                "Retry-After",
                                                "X-RateLimit-Limit",
                                                "X-RateLimit-Remaining",
                                                "X-RateLimit-Reset"),
                                cors.getExposedHeaders());
        }

        @Test
        void deberiaRechazarAccesoAFindingsSinAutenticacion() throws Exception {
                mockMvc.perform(get("/api/v1/findings"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(username = "analista", roles = "ANALYST")
        void analistaNoPuedeEliminarUnHallazgo() throws Exception {
                mockMvc.perform(delete("/api/v1/findings/" + UUID.randomUUID()))
                                .andExpect(status().isForbidden());
        }

        @Test
        void deberiaDevolverUnaRespuestaJson401SinAutenticacion()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .with(anonymous()))
                                .andExpect(status().isUnauthorized())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.code")
                                                .value("UNAUTHORIZED"))
                                .andExpect(jsonPath("$.message")
                                                .value(
                                                                "La autenticación es necesaria "
                                                                                + "para acceder a este recurso"))
                                .andExpect(jsonPath("$.errors")
                                                .isEmpty());
        }

        @Test
        @WithMockUser(username = "analista", roles = "ANALYST")
        void deberiaDevolverUnaRespuestaJson403SiElAnalistaElimina()
                        throws Exception {

                UUID findingId = UUID.randomUUID();

                mockMvc.perform(delete(
                                "/api/v1/findings/{id}",
                                findingId))
                                .andExpect(status().isForbidden())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.code")
                                                .value("FORBIDDEN"))
                                .andExpect(jsonPath("$.message")
                                                .value(
                                                                "El usuario no tiene permisos "
                                                                                + "para acceder a este recurso"))
                                .andExpect(jsonPath("$.errors")
                                                .isEmpty());
        }

        @Test
        @WithMockUser(username = "analista", roles = "ANALYST")
        void deberiaMantenerCsrfFueraDeLaApi()
                        throws Exception {

                mockMvc.perform(post("/ruta-interna"))
                                .andExpect(status().isForbidden());
        }

        @Test
        void deberiaServirElPanelSinAutenticacionYMantenerProtegidaLaApi()
                        throws Exception {

                mockMvc.perform(get("/"))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/api/v1/findings"))
                                .andExpect(status().isUnauthorized());
        }
}
