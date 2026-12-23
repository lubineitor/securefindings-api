package com.securefindings.finding.api;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.finding.application.FindingExportLimitExceededException;
import com.securefindings.finding.application.FindingNotFoundException;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.application.FindingStatusTransitionException;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingController.class)
@Import({
                SecurityConfig.class,
                GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingControllerTest {

        @Autowired
        private WebApplicationContext context;

        @MockitoBean
        private FindingService findingService;

        private MockMvc mockMvc;

        @MockitoBean
        private FindingCsvExporter findingCsvExporter;

        @BeforeEach
        void configurarMockMvc() {
                mockMvc = MockMvcBuilders
                                .webAppContextSetup(context)
                                .apply(springSecurity())
                                .build();
        }

        @Test
        void deberiaDevolverUnaListaVacia() throws Exception {
                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(new PageImpl<>(
                                                List.of(),
                                                PageRequest.of(0, 20),
                                                0));

                mockMvc.perform(get("/api/v1/findings"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content").isArray())
                                .andExpect(jsonPath("$.content").isEmpty())
                                .andExpect(jsonPath("$.page").value(0))
                                .andExpect(jsonPath("$.size").value(20))
                                .andExpect(jsonPath("$.totalElements").value(0))
                                .andExpect(jsonPath("$.totalPages").value(0))
                                .andExpect(jsonPath("$.first").value(true))
                                .andExpect(jsonPath("$.last").value(true));
        }

        @Test
        void deberiaCrearUnHallazgo() throws Exception {
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH);

                when(findingService.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                null,
                                null))
                                .thenReturn(finding);

                mockMvc.perform(post("/api/v1/findings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "title": "SQL Injection",
                                                    "description": "Entrada de usuario sin validar",
                                                    "severity": "HIGH"
                                                }
                                                """))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.id")
                                                .value(finding.id().toString()))
                                .andExpect(jsonPath("$.title").value("SQL Injection"))
                                .andExpect(jsonPath("$.description")
                                                .value("Entrada de usuario sin validar"))
                                .andExpect(jsonPath("$.severity").value("HIGH"))
                                .andExpect(jsonPath("$.status").value("OPEN"));

                verify(findingService).create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                null,
                                null);
        }

        @Test
        void deberiaCrearUnHallazgoAsociadoAUnActivo() throws Exception {
                UUID assetId = UUID.fromString(
                                "22222222-2222-2222-2222-222222222222");

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingService.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                assetId,
                                null))
                                .thenReturn(finding);

                mockMvc.perform(post("/api/v1/findings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "title": "SQL Injection",
                                                    "description": "Entrada de usuario sin validar",
                                                    "severity": "HIGH",
                                                    "assetId": "22222222-2222-2222-2222-222222222222"
                                                }
                                                """))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.assetId")
                                                .value(assetId.toString()));

                verify(findingService).create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                assetId,
                                null);
        }

        @Test
        void deberiaRechazarUnTituloVacio() throws Exception {
                mockMvc.perform(post("/api/v1/findings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "title": " ",
                                                    "description": "Descripción válida",
                                                    "severity": "HIGH"
                                                }
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.title")
                                                .value("El título es obligatorio"));
        }

        @Test
        void deberiaRechazarUnaPeticionSinSeveridad() throws Exception {
                mockMvc.perform(post("/api/v1/findings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "title": "SQL Injection",
                                                    "description": "Descripción válida"
                                                }
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.severity")
                                                .value("La severidad es obligatoria"));
        }

        @Test
        void deberiaObtenerUnHallazgoPorSuIdentificador()
                        throws Exception {

                Finding finding = Finding.create(
                                "Cross-Site Scripting",
                                "Contenido no escapado correctamente",
                                FindingSeverity.MEDIUM);

                when(findingService.getById(finding.id()))
                                .thenReturn(finding);

                mockMvc.perform(get(
                                "/api/v1/findings/{id}",
                                finding.id()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id")
                                                .value(finding.id().toString()))
                                .andExpect(jsonPath("$.title")
                                                .value("Cross-Site Scripting"))
                                .andExpect(jsonPath("$.severity")
                                                .value("MEDIUM"))
                                .andExpect(jsonPath("$.status")
                                                .value("OPEN"));
        }

        @Test
        void deberiaDevolver404SiElHallazgoNoExiste()
                        throws Exception {

                UUID id = UUID.randomUUID();

                when(findingService.getById(id))
                                .thenThrow(new FindingNotFoundException(id));

                mockMvc.perform(get(
                                "/api/v1/findings/{id}",
                                id))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.code")
                                                .value("FINDING_NOT_FOUND"))
                                .andExpect(jsonPath("$.message")
                                                .value(
                                                                "No se ha encontrado el hallazgo "
                                                                                + "con identificador: " + id));
        }

        @Test
        void deberiaFiltrarLosHallazgosPorSeveridad()
                        throws Exception {

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Consulta sin parametrizar",
                                FindingSeverity.HIGH);

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                FindingSeverity.HIGH,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(new PageImpl<>(
                                                List.of(finding),
                                                PageRequest.of(0, 20),
                                                1));

                mockMvc.perform(get("/api/v1/findings")
                                .param("severity", "HIGH"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].severity")
                                                .value("HIGH"))
                                .andExpect(jsonPath("$.totalElements")
                                                .value(1));
        }

        @Test
        void deberiaFiltrarLosHallazgosPorEstado()
                        throws Exception {

                Finding finding = Finding.create(
                                "Cross-Site Scripting",
                                "Contenido sin escapar",
                                FindingSeverity.MEDIUM);

                Finding inProgressFinding = finding.withStatus(
                                FindingStatus.IN_PROGRESS);

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                FindingStatus.IN_PROGRESS,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(new PageImpl<>(
                                                List.of(inProgressFinding),
                                                PageRequest.of(0, 20),
                                                1));

                mockMvc.perform(get("/api/v1/findings")
                                .param("status", "IN_PROGRESS"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].status")
                                                .value("IN_PROGRESS"))
                                .andExpect(jsonPath("$.totalElements")
                                                .value(1));
        }

        @Test
        void deberiaFiltrarLosHallazgosPorSeveridadYEstado()
                        throws Exception {

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Consulta sin parametrizar",
                                FindingSeverity.CRITICAL);

                Finding inProgressFinding = finding.withStatus(
                                FindingStatus.IN_PROGRESS);

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                FindingSeverity.CRITICAL,
                                FindingStatus.IN_PROGRESS,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(new PageImpl<>(
                                                List.of(inProgressFinding),
                                                PageRequest.of(0, 20),
                                                1));

                mockMvc.perform(get("/api/v1/findings")
                                .param("severity", "CRITICAL")
                                .param("status", "IN_PROGRESS"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].severity")
                                                .value("CRITICAL"))
                                .andExpect(jsonPath("$.content[0].status")
                                                .value("IN_PROGRESS"))
                                .andExpect(jsonPath("$.totalElements")
                                                .value(1));
        }

        @Test
        void deberiaBuscarLosHallazgosPorTexto()
                        throws Exception {

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Consulta sin parametrizar",
                                FindingSeverity.HIGH);

                when(findingService.findPage(
                                0,
                                20,
                                "SQL",
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(new PageImpl<>(
                                                List.of(finding),
                                                PageRequest.of(0, 20),
                                                1));

                mockMvc.perform(get("/api/v1/findings")
                                .param("q", "SQL"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].title")
                                                .value("SQL Injection"))
                                .andExpect(jsonPath("$.totalElements")
                                                .value(1));
        }

        @Test
        void deberiaOrdenarLosHallazgosPorTituloDeFormaAscendente()
                        throws Exception {

                Finding finding = Finding.create(
                                "Cross-Site Scripting",
                                "Contenido sin escapar",
                                FindingSeverity.MEDIUM);

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.TITLE,
                                FindingSortDirection.ASC))
                                .thenReturn(new PageImpl<>(
                                                List.of(finding),
                                                PageRequest.of(0, 20),
                                                1));

                mockMvc.perform(get("/api/v1/findings")
                                .param("sortBy", "title")
                                .param("direction", "ASC"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].title")
                                                .value("Cross-Site Scripting"))
                                .andExpect(jsonPath("$.totalElements")
                                                .value(1));

                verify(findingService).findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.TITLE,
                                FindingSortDirection.ASC);
        }

        @Test
        void deberiaOrdenarLosHallazgosPorFechaLimite()
                        throws Exception {

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.ASC))
                                .thenReturn(new PageImpl<>(
                                                List.of(),
                                                PageRequest.of(0, 20),
                                                0));

                mockMvc.perform(get("/api/v1/findings")
                                .param("sortBy", "dueAt")
                                .param("direction", "ASC"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content").isEmpty());

                verify(findingService).findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.ASC);
        }

        @Test
        void deberiaRechazarUnaPaginaNegativa()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("page", "-1"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.page")
                                                .exists());

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnTamanoSuperiorAlPermitido()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("size", "101"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.size")
                                                .exists());

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnaSeveridadInvalida()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("severity", "URGENT"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.severity")
                                                .exists());

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnEstadoInvalido()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("status", "INVALID"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.status")
                                                .exists());

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaActualizarElEstadoDeUnHallazgo()
                        throws Exception {

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH);

                Finding updatedFinding = finding.withStatus(
                                FindingStatus.RESOLVED);

                when(findingService.updateStatus(
                                finding.id(),
                                FindingStatus.RESOLVED))
                                .thenReturn(updatedFinding);

                mockMvc.perform(patch(
                                "/api/v1/findings/{id}/status",
                                finding.id())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "status": "RESOLVED"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id")
                                                .value(finding.id().toString()))
                                .andExpect(jsonPath("$.status")
                                                .value("RESOLVED"));
        }

        @Test
        void deberiaRechazarActualizacionSinEstado()
                        throws Exception {

                UUID id = UUID.randomUUID();

                mockMvc.perform(patch(
                                "/api/v1/findings/{id}/status",
                                id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.status")
                                                .value("El estado es obligatorio"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaActualizarLosDatosDeUnHallazgo()
                        throws Exception {

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);

                Finding updatedFinding = finding.withDetails(
                                "SQL Injection corregida",
                                "Entrada validada correctamente",
                                FindingSeverity.CRITICAL);

                when(findingService.update(
                                finding.id(),
                                "SQL Injection corregida",
                                "Entrada validada correctamente",
                                FindingSeverity.CRITICAL,
                                null))
                                .thenReturn(updatedFinding);

                mockMvc.perform(put(
                                "/api/v1/findings/{id}",
                                finding.id())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "title": "SQL Injection corregida",
                                                    "description": "Entrada validada correctamente",
                                                    "severity": "CRITICAL"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id")
                                                .value(finding.id().toString()))
                                .andExpect(jsonPath("$.title")
                                                .value("SQL Injection corregida"))
                                .andExpect(jsonPath("$.description")
                                                .value("Entrada validada correctamente"))
                                .andExpect(jsonPath("$.severity")
                                                .value("CRITICAL"))
                                .andExpect(jsonPath("$.status")
                                                .value("OPEN"));
        }

        @Test
        @WithMockUser(username = "administrador", roles = "ADMIN")
        void deberiaEliminarUnHallazgo()
                        throws Exception {

                UUID id = UUID.randomUUID();

                mockMvc.perform(delete(
                                "/api/v1/findings/{id}",
                                id))
                                .andExpect(status().isNoContent());
        }

        @Test
        @WithMockUser(username = "administrador", roles = "ADMIN")
        void deberiaDevolver404AlEliminarUnHallazgoInexistente()
                        throws Exception {

                UUID id = UUID.randomUUID();

                doThrow(new FindingNotFoundException(id))
                                .when(findingService)
                                .deleteById(id);

                mockMvc.perform(delete(
                                "/api/v1/findings/{id}",
                                id))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.code")
                                                .value("FINDING_NOT_FOUND"));
        }

        @Test
        void deberiaRechazarUnaPaginaNegativaEnElListado()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("page", "-1"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnTamanoDePaginaCeroEnElListado()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("size", "0"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnTamanoSuperiorAlPermitidoEnElListado()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("size", "101"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnCampoDeOrdenacionNoPermitido()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("sortBy", "password"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.sortBy")
                                                .value("El campo de ordenación no está permitido"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnaDireccionDeOrdenacionNoPermitida()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("direction", "RANDOM"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code")
                                                .value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.direction")
                                                .value("La dirección de ordenación no está permitida"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnaTransicionDeEstadoInvalida()
                        throws Exception {

                UUID id = UUID.randomUUID();

                doThrow(new FindingStatusTransitionException(
                                id,
                                FindingStatus.RESOLVED,
                                FindingStatus.FALSE_POSITIVE))
                                .when(findingService)
                                .updateStatus(
                                                id,
                                                FindingStatus.FALSE_POSITIVE);

                mockMvc.perform(patch(
                                "/api/v1/findings/{id}/status",
                                id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "status": "FALSE_POSITIVE"
                                                }
                                                """))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.code")
                                                .value("INVALID_STATUS_TRANSITION"));
        }

        @Test
        void deberiaFiltrarLosHallazgosPorRangoDeFechaDeCreacion()
                        throws Exception {

                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-17T23:59:59Z");

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                createdFrom,
                                createdTo))
                                .thenReturn(new PageImpl<>(
                                                List.of(),
                                                PageRequest.of(0, 20),
                                                0));

                mockMvc.perform(get("/api/v1/findings")
                                .param("createdFrom", "2026-10-01T00:00:00Z")
                                .param("createdTo", "2026-10-17T23:59:59Z"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.totalElements").value(0));

                verify(findingService).findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                createdFrom,
                                createdTo);
        }

        @Test
        void deberiaFiltrarLosHallazgosPorRangoDeFechaLimite()
                        throws Exception {

                Instant dueAtFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant dueAtTo = Instant.parse("2026-10-17T23:59:59Z");

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                null,
                                null,
                                null,
                                dueAtFrom,
                                dueAtTo))
                                .thenReturn(new PageImpl<>(
                                                List.of(),
                                                PageRequest.of(0, 20),
                                                0));

                mockMvc.perform(get("/api/v1/findings")
                                .param("dueAtFrom", dueAtFrom.toString())
                                .param("dueAtTo", dueAtTo.toString()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.totalElements").value(0));

                verify(findingService).findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                null,
                                null,
                                null,
                                dueAtFrom,
                                dueAtTo);
        }

        @Test
        void deberiaRechazarUnRangoInvertidoDeFechaLimite()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("dueAtFrom", "2026-10-18T00:00:00Z")
                                .param("dueAtTo", "2026-10-17T00:00:00Z"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.parameter")
                                                .value("dueAtFrom debe ser anterior o igual a dueAtTo"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnRangoDeFechasInvertido()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("createdFrom", "2026-10-18T00:00:00Z")
                                .param("createdTo", "2026-10-17T00:00:00Z"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.parameter")
                                                .value("createdFrom debe ser anterior o igual a createdTo"));

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaRechazarUnaFechaDeCreacionConFormatoInvalido()
                        throws Exception {

                mockMvc.perform(get("/api/v1/findings")
                                .param("createdFrom", "17-10-2026"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.errors.createdFrom").exists());

                verifyNoInteractions(findingService);
        }

        @Test
        void deberiaDevolverElResumenDeHallazgos() throws Exception {
                FindingSummary summary = new FindingSummary(
                                2L,
                                Map.of(
                                                FindingStatus.OPEN, 1L,
                                                FindingStatus.IN_PROGRESS, 1L,
                                                FindingStatus.RESOLVED, 0L,
                                                FindingStatus.FALSE_POSITIVE, 0L),
                                Map.of(
                                                FindingSeverity.LOW, 0L,
                                                FindingSeverity.MEDIUM, 1L,
                                                FindingSeverity.HIGH, 1L,
                                                FindingSeverity.CRITICAL, 0L));

                when(findingService.getSummary(null, null, null)).thenReturn(summary);

                mockMvc.perform(get("/api/v1/findings/summary"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.total").value(2))
                                .andExpect(jsonPath("$.byStatus.OPEN").value(1))
                                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                                .andExpect(jsonPath("$.bySeverity.MEDIUM").value(1))
                                .andExpect(jsonPath("$.bySeverity.HIGH").value(1));

                verify(findingService).getSummary(null, null, null);
        }

        @Test
        void deberiaFiltrarElResumenPorIntervaloDeCreacion() throws Exception {
                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-19T23:59:59Z");
                FindingSummary summary = new FindingSummary(0L, Map.of(), Map.of());

                when(findingService.getSummary(createdFrom, createdTo, null))
                                .thenReturn(summary);

                mockMvc.perform(get("/api/v1/findings/summary")
                                .param("createdFrom", createdFrom.toString())
                                .param("createdTo", createdTo.toString()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.total").value(0));

                verify(findingService).getSummary(createdFrom, createdTo, null);
        }

        @Test
        void deberiaExportarHallazgosConLosFiltrosRecibidos() throws Exception {
                Instant createdFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant createdTo = Instant.parse("2026-10-19T23:59:59Z");
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH);
                List<Finding> findings = List.of(finding);
                String csv = "\"id\",\"title\"\r\n";

                when(findingService.findForExport(
                                "SQL",
                                FindingSeverity.HIGH,
                                FindingStatus.OPEN,
                                createdFrom,
                                createdTo,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.ASC))
                                .thenReturn(findings);
                when(findingCsvExporter.toCsv(findings)).thenReturn(csv);

                mockMvc.perform(get("/api/v1/findings/export")
                                .param("q", "SQL")
                                .param("severity", "HIGH")
                                .param("status", "OPEN")
                                .param("createdFrom", createdFrom.toString())
                                .param("createdTo", createdTo.toString())
                                .param("sortBy", "dueAt")
                                .param("direction", "ASC"))
                                .andExpect(status().isOk())
                                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                                .andExpect(header().string(
                                                "Content-Disposition",
                                                "attachment; filename=\"securefindings.csv\""))
                                .andExpect(header().string("Cache-Control", "no-store"))
                                .andExpect(content().string(csv));

                verify(findingService).findForExport(
                                "SQL",
                                FindingSeverity.HIGH,
                                FindingStatus.OPEN,
                                createdFrom,
                                createdTo,
                                null,
                                null,
                                null,
                                FindingSortField.DUE_AT,
                                FindingSortDirection.ASC);
        }

        @Test
        void deberiaExportarHallazgosFiltradosPorFechaLimite() throws Exception {
                Instant dueAtFrom = Instant.parse("2026-10-01T00:00:00Z");
                Instant dueAtTo = Instant.parse("2026-10-19T23:59:59Z");
                List<Finding> findings = List.of();
                String csv = "\"id\",\"title\"\r\n";

                when(findingService.findForExport(
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                dueAtFrom,
                                dueAtTo,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(findings);
                when(findingCsvExporter.toCsv(findings)).thenReturn(csv);

                mockMvc.perform(get("/api/v1/findings/export")
                                .param("dueAtFrom", dueAtFrom.toString())
                                .param("dueAtTo", dueAtTo.toString()))
                                .andExpect(status().isOk())
                                .andExpect(content().string(csv));

                verify(findingService).findForExport(
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                dueAtFrom,
                                dueAtTo,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC);
        }

        @Test
        void deberiaDevolver413SiLaExportacionSuperaElLimite() throws Exception {
                when(findingService.findForExport(
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenThrow(new FindingExportLimitExceededException(
                                                FindingService.MAX_EXPORT_ROWS));

                mockMvc.perform(get("/api/v1/findings/export"))
                                .andExpect(status().is(413))
                                .andExpect(jsonPath("$.code").value("EXPORT_LIMIT_EXCEEDED"))
                                .andExpect(jsonPath("$.errors.limit")
                                                .value(String.valueOf(FindingService.MAX_EXPORT_ROWS)));
        }

        @Test
        void deberiaFiltrarLosHallazgosPorActivo() throws Exception {
                UUID assetId = UUID.fromString(
                                "22222222-2222-2222-2222-222222222222");
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingService.findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                null,
                                null,
                                assetId))
                                .thenReturn(new PageImpl<>(List.of(finding)));

                mockMvc.perform(get("/api/v1/findings")
                                .param("assetId", assetId.toString()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].id")
                                                .value(finding.id().toString()))
                                .andExpect(jsonPath("$.content[0].assetId")
                                                .value(assetId.toString()));

                verify(findingService).findPage(
                                0,
                                20,
                                null,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC,
                                null,
                                null,
                                assetId);
        }

        @Test
        void deberiaAsociarUnActivoAUnHallazgo() throws Exception {
                UUID assetId = UUID.fromString(
                                "22222222-2222-2222-2222-222222222222");
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingService.updateAsset(finding.id(), assetId))
                                .thenReturn(finding);

                mockMvc.perform(patch(
                                "/api/v1/findings/{id}/asset",
                                finding.id())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "assetId": "22222222-2222-2222-2222-222222222222"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id")
                                                .value(finding.id().toString()))
                                .andExpect(jsonPath("$.assetId")
                                                .value(assetId.toString()));

                verify(findingService).updateAsset(finding.id(), assetId);
        }

        @Test
        void deberiaDesvincularUnActivoDeUnHallazgoComoAnalista() throws Exception {
                UUID assetId = UUID.fromString(
                                "22222222-2222-2222-2222-222222222222");
                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada de usuario sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                when(findingService.updateAsset(finding.id(), null))
                                .thenReturn(finding.withAssetId(null));

                mockMvc.perform(delete(
                                "/api/v1/findings/{id}/asset",
                                finding.id()))
                                .andExpect(status().isNoContent());

                verify(findingService).updateAsset(finding.id(), null);
        }

        @Test
        void deberiaExportarHallazgosFiltradosPorActivo() throws Exception {
                UUID assetId = UUID.fromString(
                                "22222222-2222-2222-2222-222222222222");

                Finding finding = Finding.create(
                                "SQL Injection",
                                "Entrada sin validar",
                                FindingSeverity.HIGH,
                                assetId);

                List<Finding> findings = List.of(finding);
                String csv = "\"id\",\"assetId\"\r\n";

                when(findingService.findForExport(
                                null,
                                null,
                                null,
                                null,
                                null,
                                assetId,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC))
                                .thenReturn(findings);

                when(findingCsvExporter.toCsv(findings))
                                .thenReturn(csv);

                mockMvc.perform(get("/api/v1/findings/export")
                                .param("assetId", assetId.toString()))
                                .andExpect(status().isOk())
                                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                                .andExpect(content().string(csv));

                verify(findingService).findForExport(
                                null,
                                null,
                                null,
                                null,
                                null,
                                assetId,
                                null,
                                null,
                                FindingSortField.CREATED_AT,
                                FindingSortDirection.DESC);
        }

        @Test
        void deberiaFiltrarElResumenPorActivo() throws Exception {
                UUID assetId = UUID.fromString(
                                "22222222-2222-2222-2222-222222222222");

                FindingSummary summary = new FindingSummary(
                                1L,
                                Map.of(FindingStatus.OPEN, 1L),
                                Map.of(FindingSeverity.HIGH, 1L));

                when(findingService.getSummary(null, null, assetId))
                                .thenReturn(summary);

                mockMvc.perform(get("/api/v1/findings/summary")
                                .param("assetId", assetId.toString()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.total").value(1))
                                .andExpect(jsonPath("$.byStatus.OPEN").value(1))
                                .andExpect(jsonPath("$.bySeverity.HIGH").value(1));

                verify(findingService).getSummary(null, null, assetId);
        }
}
