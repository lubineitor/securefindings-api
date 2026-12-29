package com.securefindings.finding.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import com.securefindings.asset.application.AssetArchivedException;
import com.securefindings.finding.application.FindingBulkAssetService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingBulkAssetController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingBulkAssetControllerTest {

    private static final String ENDPOINT = "/api/v1/findings/asset/bulk";
    private static final UUID ASSET_ID = UUID.fromString(
            "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private FindingBulkAssetService bulkAssetService;

    private MockMvc mockMvc;

    @BeforeEach
    void configureMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaAsociarUnActivoAUnLote() throws Exception {
        List<UUID> ids = List.of(FIRST_ID, SECOND_ID);
        when(bulkAssetService.updateAsset(ids, ASSET_ID))
                .thenReturn(List.of(
                        finding(FIRST_ID).withAssetId(ASSET_ID),
                        finding(SECOND_ID).withAssetId(ASSET_ID)));

        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ],
                          "assetId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "updatedCount": 2,
                          "assetId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ]
                        }
                        """));

        verify(bulkAssetService).updateAsset(ids, ASSET_ID);
    }

    @Test
    void deberiaDesvincularActivosConAssetIdNulo() throws Exception {
        List<UUID> ids = List.of(FIRST_ID, SECOND_ID);
        when(bulkAssetService.updateAsset(ids, null))
                .thenReturn(List.of(finding(FIRST_ID), finding(SECOND_ID)));

        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ],
                          "assetId": null
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "updatedCount": 2,
                          "assetId": null,
                          "findingIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ]
                        }
                        """));

        verify(bulkAssetService).updateAsset(ids, null);
    }

    @Test
    void deberiaRechazarAssetIdOmitido() throws Exception {
        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": ["11111111-1111-1111-1111-111111111111"]
                        }
                        """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(bulkAssetService);
    }

    @Test
    void deberiaDevolverConflictoSiElActivoEstaArchivado() throws Exception {
        List<UUID> ids = List.of(FIRST_ID);
        when(bulkAssetService.updateAsset(ids, ASSET_ID))
                .thenThrow(new AssetArchivedException(ASSET_ID));

        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": ["11111111-1111-1111-1111-111111111111"],
                          "assetId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
                        }
                        """))
                .andExpect(status().isConflict());

        verify(bulkAssetService).updateAsset(ids, ASSET_ID);
    }

    @Test
    @WithMockUser(username = "metrics", roles = "METRICS_READER")
    void deberiaRechazarElAccesoAlRolMetricsReader() throws Exception {
        mockMvc.perform(patch(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "findingIds": ["11111111-1111-1111-1111-111111111111"],
                          "assetId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
                        }
                        """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(bulkAssetService);
    }

    private Finding finding(UUID id) {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        return new Finding(
                id,
                "Hallazgo de prueba",
                "Descripción del hallazgo",
                FindingSeverity.HIGH,
                FindingStatus.OPEN,
                now,
                now,
                null,
                null);
    }
}
