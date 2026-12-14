package com.securefindings.comment.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.comment.application.FindingCommentService;
import com.securefindings.comment.domain.FindingCommentRevision;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingCommentController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingCommentHistoryControllerTest {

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
    void deberiaDevolverElHistorialPaginado() throws Exception {
        UUID findingId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();

        FindingCommentRevision revision = new FindingCommentRevision(
                UUID.randomUUID(),
                commentId,
                findingId,
                ORGANIZATION_ID,
                "Texto anterior",
                "Texto actualizado",
                "analista",
                Instant.parse("2026-12-14T10:00:00Z"),
                "request-123");

        when(commentService.findHistory(findingId, commentId, 0, 20))
                .thenReturn(new PageImpl<>(
                        List.of(revision),
                        PageRequest.of(0, 20),
                        1));

        mockMvc.perform(get(
                "/api/v1/findings/{findingId}/comments/{commentId}/history",
                findingId,
                commentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].commentId")
                        .value(commentId.toString()))
                .andExpect(jsonPath("$.content[0].previousContent")
                        .value("Texto anterior"))
                .andExpect(jsonPath("$.content[0].newContent")
                        .value("Texto actualizado"))
                .andExpect(jsonPath("$.content[0].editor").value("analista"))
                .andExpect(jsonPath("$.content[0].requestId").value("request-123"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(commentService).findHistory(findingId, commentId, 0, 20);
    }

    @Test
    void deberiaRechazarUnaPaginaNegativa() throws Exception {
        mockMvc.perform(get(
                "/api/v1/findings/{findingId}/comments/{commentId}/history",
                UUID.randomUUID(),
                UUID.randomUUID())
                .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(commentService);
    }
}