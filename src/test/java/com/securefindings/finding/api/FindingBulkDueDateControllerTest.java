package com.securefindings.finding.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import com.securefindings.finding.application.FindingBulkDueDateService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingBulkDueDateController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingBulkDueDateControllerTest {

    private static final String ENDPOINT = "/api/v1/findings/due-at/bulk";

    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    private static final Instant DUE_AT = Instant.parse(
            "2026-12-20T10:00:00Z");

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private FindingBulkDueDateService bulkDueDateService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaActualizarLasFechasYDevolverLosIds() throws Exception {
        List<UUID> ids = List.of(FIRST_ID, SECOND_ID);

        Finding first = finding(
                FIRST_ID,
                "Primer hallazgo",
                FindingSeverity.HIGH);

        Finding second = finding(
                SECOND_ID,
                "Segundo hallazgo",
                FindingSeverity.MEDIUM);

        when(bulkDueDateService.updateDueDates(ids, DUE_AT))
                .thenReturn(List.of(
                        first.withDueAt(DUE_AT),
                        second.withDueAt(DUE_AT)));

        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ],
                          "dueAt": "2026-12-20T10:00:00Z"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(2))
                .andExpect(jsonPath("$.dueAt").value(DUE_AT.toString()))
                .andExpect(jsonPath("$.findingIds[0]")
                        .value(FIRST_ID.toString()))
                .andExpect(jsonPath("$.findingIds[1]")
                        .value(SECOND_ID.toString()));

        verify(bulkDueDateService).updateDueDates(ids, DUE_AT);
    }

    @Test
    void deberiaRechazarUnaListaVacia() throws Exception {
        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [],
                          "dueAt": "2026-12-20T10:00:00Z"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(bulkDueDateService);
    }

    @Test
    void deberiaPermitirEliminarLaFechaLimiteEnLote() throws Exception {
        List<UUID> ids = List.of(FIRST_ID, SECOND_ID);
        when(bulkDueDateService.updateDueDates(ids, null))
                .thenReturn(List.of(
                        finding(FIRST_ID, "Primer hallazgo", FindingSeverity.HIGH),
                        finding(SECOND_ID, "Segundo hallazgo", FindingSeverity.MEDIUM)));

        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ],
                          "dueAt": null
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "updatedCount": 2,
                          "dueAt": null,
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ]
                        }
                        """));

        verify(bulkDueDateService).updateDueDates(ids, null);
    }

    @Test
    void deberiaRechazarLaFechaLimiteOmitida() throws Exception {
        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111"
                          ]
                        }
                        """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(bulkDueDateService);
    }

    @Test
    @WithMockUser(username = "metrics", roles = "METRICS_READER")
    void deberiaRechazarElAccesoAlRolMetricsReader() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isForbidden());

        verifyNoInteractions(bulkDueDateService);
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
