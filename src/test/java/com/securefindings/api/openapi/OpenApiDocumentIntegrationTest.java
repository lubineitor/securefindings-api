package com.securefindings.api.openapi;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest
class OpenApiDocumentIntegrationTest {

        @SuppressWarnings("resource")
        @Container
        static final PostgreSQLContainer postgres = new PostgreSQLContainer(
                        "postgres:17-alpine")
                        .withDatabaseName("securefindings_openapi_test")
                        .withUsername("securefindings_openapi_test")
                        .withPassword("securefindings_openapi_test");

        @Autowired
        private WebApplicationContext context;

        private MockMvc mockMvc;

        @DynamicPropertySource
        static void registrarPropiedadesPostgres(
                        DynamicPropertyRegistry registry) {

                registry.add("spring.datasource.url", postgres::getJdbcUrl);
                registry.add("spring.datasource.username", postgres::getUsername);
                registry.add("spring.datasource.password", postgres::getPassword);
        }

        @BeforeEach
        void configurarMockMvc() {
                mockMvc = MockMvcBuilders
                                .webAppContextSetup(context)
                                .apply(springSecurity())
                                .build();
        }

        @Test
        void deberiaPublicarLaEspecificacionOpenApiConElEsquemaBearer()
                        throws Exception {

                mockMvc.perform(get("/v3/api-docs"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.info.title")
                                                .value("SecureFindings API"))
                                .andExpect(jsonPath("$.info.version")
                                                .value("v1"))
                                .andExpect(jsonPath(
                                                "$.components.securitySchemes.bearerAuth.type")
                                                .value("http"))
                                .andExpect(jsonPath(
                                                "$.components.securitySchemes.bearerAuth.scheme")
                                                .value("bearer"))
                                .andExpect(jsonPath(
                                                "$.paths['/api/v1/findings'].get.responses['429']")
                                                .exists());
        }
}
