package com.securefindings.asset.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import com.securefindings.asset.application.AssetBulkDeleteService;
import com.securefindings.asset.application.AssetHasFindingsException;
import com.securefindings.asset.application.AssetNotFoundException;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = AssetBulkDeleteController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "administrador", roles = "ADMIN")
class AssetBulkDeleteControllerTest {

    private static final String ENDPOINT = "/api/v1/assets/bulk";
    private static final UUID FIRST_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private AssetBulkDeleteService assetBulkDeleteService;

    private MockMvc mockMvc;

    @BeforeEach
    void configureMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaEliminarUnLoteYDevolverLosIdentificadores() throws Exception {
        List<UUID> ids = List.of(FIRST_ID, SECOND_ID);
        when(assetBulkDeleteService.delete(ids)).thenReturn(ids);

        mockMvc.perform(delete(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "assetIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ]
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "deletedCount": 2,
                          "assetIds": [
                            "11111111-1111-1111-1111-111111111111",
                            "22222222-2222-2222-2222-222222222222"
                          ]
                        }
                        """));

        verify(assetBulkDeleteService).delete(ids);
    }

    @Test
    void deberiaRechazarUnaListaVaciaAntesDeLlamarAlServicio() throws Exception {
        mockMvc.perform(delete(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "assetIds": [] }
                        """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(assetBulkDeleteService);
    }

    @Test
    @WithMockUser(username = "analista", roles = "ANALYST")
    void deberiaImpedirLaEliminacionMasivaAUnAnalista() throws Exception {
        mockMvc.perform(delete(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "assetIds": ["11111111-1111-1111-1111-111111111111"] }
                        """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(assetBulkDeleteService);
    }

    @Test
    void deberiaDevolver404SiUnActivoNoPerteneceALaOrganizacion() throws Exception {
        List<UUID> ids = List.of(FIRST_ID);
        when(assetBulkDeleteService.delete(ids))
                .thenThrow(new AssetNotFoundException(FIRST_ID));

        mockMvc.perform(delete(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "assetIds": ["11111111-1111-1111-1111-111111111111"] }
                        """))
                .andExpect(status().isNotFound());

        verify(assetBulkDeleteService).delete(ids);
    }

    @Test
    void deberiaDevolver409SiUnActivoTieneHallazgos() throws Exception {
        List<UUID> ids = List.of(FIRST_ID);
        when(assetBulkDeleteService.delete(ids))
                .thenThrow(new AssetHasFindingsException(FIRST_ID));

        mockMvc.perform(delete(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "assetIds": ["11111111-1111-1111-1111-111111111111"] }
                        """))
                .andExpect(status().isConflict());

        verify(assetBulkDeleteService).delete(ids);
    }
}
