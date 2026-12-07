package com.securefindings.asset.api;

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
import com.securefindings.asset.application.AssetExportLimitExceededException;
import com.securefindings.asset.application.AssetRiskRankingService;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = AssetRiskRankingController.class)
@Import({
                SecurityConfig.class,
                GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class AssetRiskRankingControllerTest {

        private static final UUID ASSET_ID = UUID.fromString(
                        "22222222-2222-2222-2222-222222222222");

        @Autowired
        private WebApplicationContext context;

        @MockitoBean
        private AssetRiskRankingService rankingService;

        @MockitoBean
        private AssetRiskRankingCsvExporter csvExporter;

        private MockMvc mockMvc;

        @BeforeEach
        void configurarMockMvc() {
                mockMvc = MockMvcBuilders
                                .webAppContextSetup(context)
                                .apply(springSecurity())
                                .build();
        }

        @Test
        void deberiaDevolverElRankingPaginadoAlAnalista() throws Exception {
                when(rankingService.findPage(
                                1,
                                5,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.CRITICAL))
                                .thenReturn(sampleResponse(1, 5, 6L));

                mockMvc.perform(get("/api/v1/assets/risk-ranking")
                                .param("page", "1")
                                .param("size", "5")
                                .param("environment", "PRODUCTION")
                                .param("criticality", "CRITICAL"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.page").value(1))
                                .andExpect(jsonPath("$.size").value(5))
                                .andExpect(jsonPath("$.totalElements").value(21))
                                .andExpect(jsonPath("$.totalPages").value(5))
                                .andExpect(jsonPath("$.content[0].position").value(6))
                                .andExpect(jsonPath("$.content[0].assetId")
                                                .value(ASSET_ID.toString()))
                                .andExpect(jsonPath("$.content[0].assetName")
                                                .value("API de pagos"))
                                .andExpect(jsonPath("$.content[0].criticality")
                                                .value("CRITICAL"))
                                .andExpect(jsonPath("$.content[0].openFindingCount").value(4))
                                .andExpect(jsonPath("$.content[0].criticalFindingCount").value(2));

                verify(rankingService).findPage(
                                1,
                                5,
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.CRITICAL);
        }

        @Test
        void deberiaExportarElRankingFiltradoComoCsv() throws Exception {
                List<AssetRiskRankingItemResponse> items = List.of(sampleItem(1L));
                String csv = "\"position\",\"assetId\",\"assetName\",\"assetIdentifier\",\"criticality\",\"openFindingCount\",\"criticalFindingCount\",\"highFindingCount\",\"mediumFindingCount\",\"lowFindingCount\"\r\n";

                when(rankingService.findForExport(
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.CRITICAL))
                                .thenReturn(items);
                when(csvExporter.toCsv(items)).thenReturn(csv);

                mockMvc.perform(get("/api/v1/assets/risk-ranking/export")
                                .param("environment", "PRODUCTION")
                                .param("criticality", "CRITICAL"))
                                .andExpect(status().isOk())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.parseMediaType("text/csv")))
                                .andExpect(header().string(
                                                "Content-Disposition",
                                                "attachment; filename=\"securefindings-asset-risk-ranking.csv\""))
                                .andExpect(header().string("Cache-Control", "no-store"))
                                .andExpect(content().string(csv));

                verify(rankingService).findForExport(
                                AssetEnvironment.PRODUCTION,
                                AssetCriticality.CRITICAL);
                verify(csvExporter).toCsv(items);
        }

        @Test
        void deberiaResponder413SiLaExportacionSuperaElLimite() throws Exception {
                when(rankingService.findForExport(null, null))
                                .thenThrow(new AssetExportLimitExceededException(
                                                AssetRiskRankingService.MAX_EXPORT_ROWS));

                mockMvc.perform(get("/api/v1/assets/risk-ranking/export"))
                                .andExpect(status().is(413))
                                .andExpect(jsonPath("$.code")
                                                .value("ASSET_EXPORT_LIMIT_EXCEEDED"))
                                .andExpect(jsonPath("$.errors.limit").value("1000"));

                verifyNoInteractions(csvExporter);
        }

        @Test
        void deberiaRechazarUnFiltroDeEntornoDesconocido() throws Exception {
                mockMvc.perform(get("/api/v1/assets/risk-ranking/export")
                                .param("environment", "UNKNOWN"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

                verifyNoInteractions(rankingService, csvExporter);
        }

        @Test
        @WithMockUser(username = "admin", roles = "ADMIN")
        void deberiaPermitirElRankingAlAdministrador() throws Exception {
                when(rankingService.findPage(0, 20, null, null))
                                .thenReturn(sampleResponse(0, 20, 1L));

                mockMvc.perform(get("/api/v1/assets/risk-ranking"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.page").value(0))
                                .andExpect(jsonPath("$.size").value(20));

                verify(rankingService).findPage(0, 20, null, null);
        }

        @Test
        @WithMockUser(username = "metrics", roles = "METRICS_READER")
        void deberiaRechazarElRankingParaMetricsReader() throws Exception {
                mockMvc.perform(get("/api/v1/assets/risk-ranking"))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(rankingService, csvExporter);
        }

        @Test
        @WithMockUser(username = "metrics", roles = "METRICS_READER")
        void deberiaRechazarLaExportacionParaMetricsReader() throws Exception {
                mockMvc.perform(get("/api/v1/assets/risk-ranking/export"))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(rankingService, csvExporter);
        }

        private AssetRiskRankingResponse sampleResponse(
                        int page,
                        int size,
                        long position) {

                long totalElements = 21L;
                int totalPages = (int) ((totalElements + size - 1L) / size);

                return new AssetRiskRankingResponse(
                                List.of(sampleItem(position)),
                                page,
                                size,
                                totalElements,
                                totalPages,
                                page == 0,
                                page >= totalPages - 1);
        }

        private AssetRiskRankingItemResponse sampleItem(long position) {
                return new AssetRiskRankingItemResponse(
                                position,
                                ASSET_ID,
                                "API de pagos",
                                "https://payments.example.test",
                                AssetCriticality.CRITICAL,
                                4L,
                                2L,
                                1L,
                                1L,
                                0L);
        }
}