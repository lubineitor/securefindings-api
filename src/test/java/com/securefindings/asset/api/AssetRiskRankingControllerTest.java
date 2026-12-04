package com.securefindings.asset.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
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

                verifyNoInteractions(rankingService);
        }

        private AssetRiskRankingResponse sampleResponse(
                        int page,
                        int size,
                        long position) {

                AssetRiskRankingItemResponse item = new AssetRiskRankingItemResponse(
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

                long totalElements = 21L;
                int totalPages = (int) ((totalElements + size - 1L) / size);

                return new AssetRiskRankingResponse(
                                List.of(item),
                                page,
                                size,
                                totalElements,
                                totalPages,
                                page == 0,
                                page >= totalPages - 1);
        }
}