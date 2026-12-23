package com.securefindings.finding.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import com.securefindings.finding.application.FindingDueSoonService;
import com.securefindings.finding.application.FindingExportLimitExceededException;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingDueSoonExportController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingDueSoonExportControllerTest {

    private static final String ENDPOINT = "/api/v1/findings/due-soon/export";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private FindingDueSoonService dueSoonService;

    @MockitoBean
    private FindingCsvExporter csvExporter;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaDescargarElCsvDeHallazgosProximosAVencer()
            throws Exception {
        Instant dueAt = Instant.parse("2026-12-12T10:00:00Z");

        Finding finding = Finding.create(
                "SQL Injection",
                "Entrada sin validar",
                FindingSeverity.HIGH,
                null,
                dueAt);

        List<Finding> findings = List.of(finding);
        String csv = "\"id\",\"title\",\"description\",\"severity\",\"status\","
                + "\"createdAt\",\"updatedAt\",\"assetId\",\"dueAt\"\r\n";

        when(dueSoonService.findForExport(7)).thenReturn(findings);
        when(csvExporter.toCsv(findings)).thenReturn(csv);

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("text/csv")))
                .andExpect(header().string(
                        "Content-Disposition",
                        "attachment; filename=\"securefindings-due-soon-findings.csv\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(csv));

        verify(dueSoonService).findForExport(7);
        verify(csvExporter).toCsv(findings);
    }

    @Test
    void deberiaAplicarLosFiltrosAlExportarProximosVencimientos()
            throws Exception {
        UUID assetId = UUID.fromString("00000000-0000-0000-0000-000000000101");
        List<Finding> findings = List.of();
        String csv = "\"id\",\"title\",\"description\",\"severity\",\"status\","
                + "\"createdAt\",\"updatedAt\",\"assetId\",\"dueAt\"\r\n";

        when(dueSoonService.findForExport(14, FindingSeverity.HIGH, assetId))
                .thenReturn(findings);
        when(csvExporter.toCsv(findings)).thenReturn(csv);

        mockMvc.perform(get(ENDPOINT)
                        .param("days", "14")
                        .param("severity", "HIGH")
                        .param("assetId", assetId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(csv));

        verify(dueSoonService).findForExport(14, FindingSeverity.HIGH, assetId);
        verify(csvExporter).toCsv(findings);
    }

    @Test
    void deberiaResponder413SiLaExportacionSuperaElLimite()
            throws Exception {
        when(dueSoonService.findForExport(7))
                .thenThrow(new FindingExportLimitExceededException(
                        FindingDueSoonService.MAX_EXPORT_ROWS));

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.code")
                        .value("EXPORT_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.errors.limit").value("1000"));

        verifyNoInteractions(csvExporter);
    }

    @Test
    void deberiaRechazarUnaVentanaSuperiorA90Dias()
            throws Exception {
        mockMvc.perform(get(ENDPOINT).param("days", "91"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(dueSoonService, csvExporter);
    }

    @Test
    @WithMockUser(username = "metrics", roles = "METRICS_READER")
    void deberiaRechazarElAccesoAlRolMetricsReader()
            throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isForbidden());

        verifyNoInteractions(dueSoonService, csvExporter);
    }
}
