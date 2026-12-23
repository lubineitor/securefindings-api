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
import com.securefindings.finding.application.FindingExportLimitExceededException;
import com.securefindings.finding.application.FindingOverdueExportService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingOverdueExportController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingOverdueExportControllerTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private FindingOverdueExportService exportService;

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
    void deberiaDescargarElCsvDeHallazgosVencidos() throws Exception {
        Finding finding = Finding.create(
                "SQL Injection",
                "Entrada sin validar",
                FindingSeverity.HIGH);

        List<Finding> findings = List.of(finding);
        String csv = "\"id\",\"title\",\"description\",\"severity\",\"status\",\"createdAt\",\"updatedAt\",\"assetId\",\"dueAt\"\r\n";

        when(exportService.findForExport()).thenReturn(findings);
        when(csvExporter.toCsv(findings)).thenReturn(csv);

        mockMvc.perform(get("/api/v1/findings/overdue/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("text/csv")))
                .andExpect(header().string(
                        "Content-Disposition",
                        "attachment; filename=\"securefindings-overdue-findings.csv\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(csv));

        verify(exportService).findForExport();
        verify(csvExporter).toCsv(findings);
    }

    @Test
    void deberiaAplicarLosFiltrosAlExportarHallazgosVencidos() throws Exception {
        UUID assetId = UUID.fromString("00000000-0000-0000-0000-000000000101");
        List<Finding> findings = List.of();
        String csv = "\"id\",\"title\",\"description\",\"severity\",\"status\",\"createdAt\",\"updatedAt\",\"assetId\",\"dueAt\"\r\n";

        when(exportService.findForExport(FindingSeverity.HIGH, assetId))
                .thenReturn(findings);
        when(csvExporter.toCsv(findings)).thenReturn(csv);

        mockMvc.perform(get("/api/v1/findings/overdue/export")
                        .param("severity", "HIGH")
                        .param("assetId", assetId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(csv));

        verify(exportService).findForExport(FindingSeverity.HIGH, assetId);
        verify(csvExporter).toCsv(findings);
    }

    @Test
    void deberiaResponder413SiLaExportacionSuperaElLimite() throws Exception {
        when(exportService.findForExport())
                .thenThrow(new FindingExportLimitExceededException(
                        FindingOverdueExportService.MAX_EXPORT_ROWS));

        mockMvc.perform(get("/api/v1/findings/overdue/export"))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.code").value("EXPORT_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.errors.limit").value("1000"));

        verifyNoInteractions(csvExporter);
    }

    @Test
    @WithMockUser(username = "metrics", roles = "METRICS_READER")
    void deberiaRechazarElAccesoAlRolMetricsReader() throws Exception {
        mockMvc.perform(get("/api/v1/findings/overdue/export"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(exportService, csvExporter);
    }
}
