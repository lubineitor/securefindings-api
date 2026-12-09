package com.securefindings.finding.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingDueSoonController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingDueSoonControllerTest {

    private static final String ENDPOINT = "/api/v1/findings/due-soon";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private FindingDueSoonService dueSoonService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaDevolverLaPaginaConLosParametrosPorDefecto() throws Exception {
        Instant dueAt = Instant.parse("2026-12-10T10:00:00Z");

        Finding finding = Finding.create(
                "SQL Injection",
                "Entrada sin validar",
                FindingSeverity.HIGH,
                null,
                dueAt);

        when(dueSoonService.findDueSoon(0, 20, 7))
                .thenReturn(new PageImpl<>(
                        List.of(finding),
                        PageRequest.of(0, 20),
                        1));

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(finding.id().toString()))
                .andExpect(jsonPath("$.content[0].dueAt")
                        .value(dueAt.toString()));

        verify(dueSoonService).findDueSoon(0, 20, 7);
    }

    @Test
    void deberiaRechazarUnaVentanaSuperiorA90Dias() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("days", "91"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(dueSoonService);
    }

    @Test
    @WithMockUser(username = "metrics", roles = "METRICS_READER")
    void deberiaRechazarElAccesoAlRolMetricsReader() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isForbidden());

        verifyNoInteractions(dueSoonService);
    }
}