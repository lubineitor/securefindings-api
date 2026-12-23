package com.securefindings.finding.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.finding.application.FindingBulkSeverityService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingBulkSeverityController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingBulkSeverityControllerTest {

    private static final String ENDPOINT = "/api/v1/findings/severity/bulk";
    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private FindingBulkSeverityService bulkFindingSeverityService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaActualizarLaSeveridadYDevolverLosIds() throws Exception {
        List<UUID> ids = List.of(FIRST_ID, SECOND_ID);
        Finding first = finding(FIRST_ID, "Primer hallazgo", FindingSeverity.CRITICAL);
        Finding second = finding(SECOND_ID, "Segundo hallazgo", FindingSeverity.CRITICAL);

        when(bulkFindingSeverityService.updateSeverities(ids, FindingSeverity.CRITICAL))
                .thenReturn(List.of(first, second));

        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ],
                          "severity": "CRITICAL"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(2))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.findingIds[0]").value(FIRST_ID.toString()))
                .andExpect(jsonPath("$.findingIds[1]").value(SECOND_ID.toString()));

        verify(bulkFindingSeverityService).updateSeverities(
                ids,
                FindingSeverity.CRITICAL);
    }

    @Test
    void deberiaRechazarUnaListaVacia() throws Exception {
        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [],
                          "severity": "HIGH"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(bulkFindingSeverityService);
    }

    @Test
    void deberiaRechazarUnaSeveridadOmitida() throws Exception {
        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111"
                          ]
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(bulkFindingSeverityService);
    }

    @Test
    @WithMockUser(username = "metrics", roles = "METRICS_READER")
    void deberiaRechazarElAccesoAlRolMetricsReader() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isForbidden());

        verifyNoInteractions(bulkFindingSeverityService);
    }

    private Finding finding(
            UUID id,
            String title,
            FindingSeverity severity) {
        Instant createdAt = Instant.parse("2026-11-01T10:00:00Z");

        return new Finding(
                id,
                title,
                "Descripción del hallazgo",
                severity,
                FindingStatus.OPEN,
                createdAt,
                createdAt,
                null,
                null);
    }
}
