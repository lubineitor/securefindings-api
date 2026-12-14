package com.securefindings.comment.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.securefindings.api.error.GlobalExceptionHandler;
import com.securefindings.comment.application.FindingCommentHistoryExportLimitExceededException;
import com.securefindings.comment.application.FindingCommentService;
import com.securefindings.comment.domain.FindingCommentRevision;
import com.securefindings.security.SecurityConfig;

@WebMvcTest(controllers = FindingCommentHistoryExportController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        FindingCommentRevisionCsvExporter.class
})
@WithMockUser(username = "analista", roles = "ANALYST")
class FindingCommentHistoryExportControllerTest {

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
    void deberiaDescargarElHistorialComoCsv() throws Exception {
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

        when(commentService.findHistoryForExport(findingId, commentId))
                .thenReturn(List.of(revision));

        MvcResult result = mockMvc.perform(get(
                "/api/v1/findings/{findingId}/comments/{commentId}/history/export",
                findingId,
                commentId))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(result.getResponse().getContentType().contains("text/csv"));
        assertTrue(result.getResponse()
                .getHeader("Content-Disposition")
                .contains("comment-history-" + commentId + ".csv"));
        assertEquals(
                "no-store",
                result.getResponse().getHeader("Cache-Control"));
        assertTrue(result.getResponse()
                .getContentAsString()
                .contains("\"Texto anterior\""));
        assertTrue(result.getResponse()
                .getContentAsString()
                .contains("\"Texto actualizado\""));
    }

    @Test
    void deberiaDevolver413SiElHistorialSuperaElLimite() throws Exception {
        UUID findingId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();

        when(commentService.findHistoryForExport(findingId, commentId))
                .thenThrow(new FindingCommentHistoryExportLimitExceededException(
                        FindingCommentService.MAX_HISTORY_EXPORT_ROWS));

        mockMvc.perform(get(
                "/api/v1/findings/{findingId}/comments/{commentId}/history/export",
                findingId,
                commentId))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.code")
                        .value("EXPORT_LIMIT_EXCEEDED"));
    }
}