package com.securefindings.asset.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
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
import com.securefindings.asset.application.AssetBulkStatusService;
import com.securefindings.asset.domain.Asset;
import com.securefindings.asset.domain.AssetCriticality;
import com.securefindings.asset.domain.AssetEnvironment;
import com.securefindings.asset.domain.AssetStatus;
import com.securefindings.asset.domain.AssetType;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = AssetBulkStatusController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "admin", roles = "ADMIN")
class AssetBulkStatusControllerTest {

    private static final UUID ASSET_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final Instant DATE = Instant.parse("2026-11-01T10:00:00Z");

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private AssetBulkStatusService assetBulkStatusService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaActualizarLosEstadosYDevolverElResumenDelLote()
            throws Exception {

        Asset updatedAsset = new Asset(
                ASSET_ID,
                "API de pagos",
                "payments-api",
                AssetType.API,
                AssetEnvironment.PRODUCTION,
                AssetCriticality.HIGH,
                AssetStatus.ARCHIVED,
                DATE,
                DATE);

        when(assetBulkStatusService.updateStatuses(
                List.of(ASSET_ID),
                AssetStatus.ARCHIVED))
                .thenReturn(List.of(updatedAsset));

        mockMvc.perform(patch("/api/v1/assets/status/bulk")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "assetIds": ["11111111-1111-1111-1111-111111111111"],
                          "status": "ARCHIVED"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.requestedCount").value(1))
                .andExpect(jsonPath("$.updatedCount").value(1))
                .andExpect(jsonPath("$.unchangedCount").value(0))
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.updatedAssetIds[0]")
                        .value(ASSET_ID.toString()))
                .andExpect(jsonPath("$.unchangedAssetIds").isEmpty());

        verify(assetBulkStatusService).updateStatuses(
                List.of(ASSET_ID),
                AssetStatus.ARCHIVED);
    }

    @Test
    void deberiaRechazarUnaListaVacia()
            throws Exception {

        mockMvc.perform(patch("/api/v1/assets/status/bulk")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "assetIds": [],
                          "status": "ARCHIVED"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));

        verifyNoInteractions(assetBulkStatusService);
    }

    @Test
    @WithMockUser(username = "analista", roles = "ANALYST")
    void deberiaRechazarElAccesoDeUnAnalista()
            throws Exception {

        mockMvc.perform(patch("/api/v1/assets/status/bulk")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "assetIds": ["11111111-1111-1111-1111-111111111111"],
                          "status": "ARCHIVED"
                        }
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("FORBIDDEN"));

        verifyNoInteractions(assetBulkStatusService);
    }
}