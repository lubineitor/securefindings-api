package com.securefindings.asset.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.asset.application.AssetCsvImportService;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = AssetCsvImportController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "admin", roles = "ADMIN")
class AssetCsvImportControllerTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private AssetCsvImportService importService;

    private MockMvc mockMvc;

    @BeforeEach
    void configureMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaImportarElCsvYDevolver201() throws Exception {
        UUID assetId = UUID.fromString(
                "66666666-6666-6666-6666-666666666666");

        when(importService.importCsv(any(byte[].class), eq(false)))
                .thenReturn(new AssetCsvImportResponse(
                        1,
                        1,
                        false,
                        List.of(assetId),
                        List.of()));

        mockMvc.perform(multipart("/api/v1/assets/import")
                .file(csvFile()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(1))
                .andExpect(jsonPath("$.validatedCount").value(1))
                .andExpect(jsonPath("$.dryRun").value(false))
                .andExpect(jsonPath("$.assetIds[0]").value(assetId.toString()))
                .andExpect(jsonPath("$.errors").isEmpty());

        verify(importService).importCsv(any(byte[].class), eq(false));
    }

    @Test
    void deberiaValidarElCsvYDevolver200EnDryRun() throws Exception {
        when(importService.importCsv(any(byte[].class), eq(true)))
                .thenReturn(new AssetCsvImportResponse(
                        0,
                        1,
                        true,
                        List.of(),
                        List.of()));

        mockMvc.perform(multipart("/api/v1/assets/import")
                .file(csvFile())
                .param("dryRun", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.validatedCount").value(1))
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.assetIds").isEmpty())
                .andExpect(jsonPath("$.errors").isEmpty());

        verify(importService).importCsv(any(byte[].class), eq(true));
    }

    @Test
    void deberiaDevolver422ConLosErroresDeValidacion() throws Exception {
        when(importService.importCsv(any(byte[].class), eq(false)))
                .thenReturn(new AssetCsvImportResponse(
                        0,
                        0,
                        false,
                        List.of(),
                        List.of(new AssetCsvImportResponse.RowError(
                                3,
                                "identifier",
                                "Identificador duplicado"))));

        mockMvc.perform(multipart("/api/v1/assets/import")
                .file(csvFile()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.validatedCount").value(0))
                .andExpect(jsonPath("$.errors[0].rowNumber").value(3))
                .andExpect(jsonPath("$.errors[0].field").value("identifier"))
                .andExpect(jsonPath("$.errors[0].message").value("Identificador duplicado"));
    }

    @Test
    @WithMockUser(username = "analista", roles = "ANALYST")
    void deberiaRestringirLaImportacionAlRolAdmin() throws Exception {
        mockMvc.perform(multipart("/api/v1/assets/import")
                .file(csvFile()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(importService);
    }

    @Test
    @WithMockUser(username = "analista", roles = "ANALYST")
    void deberiaDescargarLaPlantillaParaAnalyst() throws Exception {
        mockMvc.perform(get("/api/v1/assets/import/template"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("text/csv;charset=UTF-8")))
                .andExpect(content().string(
                        "name,identifier,type,environment,criticality\r\n"))
                .andExpect(header().string(
                        "Content-Disposition",
                        org.hamcrest.Matchers.containsString(
                                "assets-import-template.csv")));
    }

    private MockMultipartFile csvFile() {
        return new MockMultipartFile(
                "file",
                "activos.csv",
                "text/csv",
                """
                        name,identifier,type,environment,criticality
                        API de pagos,payments-prod,API,PRODUCTION,HIGH
                        """.getBytes(StandardCharsets.UTF_8));
    }
}