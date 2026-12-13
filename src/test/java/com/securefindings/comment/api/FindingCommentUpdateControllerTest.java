package com.securefindings.comment.api;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.comment.application.FindingCommentNotFoundException;
import com.securefindings.comment.application.FindingCommentService;
import com.securefindings.comment.domain.FindingComment;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingCommentController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingCommentUpdateControllerTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private FindingCommentService commentService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void deberiaEditarUnComentario() throws Exception {
        UUID findingId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-12-01T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-12-02T10:00:00Z");

        FindingComment updated = new FindingComment(
                commentId,
                findingId,
                ORGANIZATION_ID,
                "analista",
                "Contenido corregido",
                createdAt,
                updatedAt);

        when(commentService.update(
                findingId,
                commentId,
                "Contenido corregido"))
                .thenReturn(updated);

        mockMvc.perform(put(
                "/api/v1/findings/{findingId}/comments/{commentId}",
                findingId,
                commentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "content": "Contenido corregido"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(commentId.toString()))
                .andExpect(jsonPath("$.findingId").value(findingId.toString()))
                .andExpect(jsonPath("$.author").value("analista"))
                .andExpect(jsonPath("$.content").value("Contenido corregido"))
                .andExpect(jsonPath("$.createdAt").value(createdAt.toString()))
                .andExpect(jsonPath("$.updatedAt").value(updatedAt.toString()));
    }

    @Test
    void deberiaRechazarUnContenidoVacio() throws Exception {
        mockMvc.perform(put(
                "/api/v1/findings/{findingId}/comments/{commentId}",
                UUID.randomUUID(),
                UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "content": " "
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.content")
                        .value("El contenido es obligatorio"));
    }

    @Test
    void deberiaDevolver403SiElUsuarioNoEsElAutor() throws Exception {
        UUID findingId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();

        when(commentService.update(findingId, commentId, "Contenido"))
                .thenThrow(new AccessDeniedException("No autorizado"));

        mockMvc.perform(put(
                "/api/v1/findings/{findingId}/comments/{commentId}",
                findingId,
                commentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "content": "Contenido"
                        }
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void deberiaDevolver404SiElComentarioNoExiste() throws Exception {
        UUID findingId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();

        when(commentService.update(findingId, commentId, "Contenido"))
                .thenThrow(new FindingCommentNotFoundException(commentId));

        mockMvc.perform(put(
                "/api/v1/findings/{findingId}/comments/{commentId}",
                findingId,
                commentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "content": "Contenido"
                        }
                        """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COMMENT_NOT_FOUND"))
                .andExpect(jsonPath("$.errors.commentId")
                        .value(commentId.toString()));
    }
}