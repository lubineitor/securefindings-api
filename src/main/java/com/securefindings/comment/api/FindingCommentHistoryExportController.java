package com.securefindings.comment.api;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.comment.application.FindingCommentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/findings/{findingId}/comments/{commentId}/history")
@Tag(name = "Comentarios")
@SecurityRequirement(name = "bearerAuth")
public class FindingCommentHistoryExportController {

    private static final MediaType CSV_UTF8 = MediaType.parseMediaType(
            "text/csv;charset=UTF-8");

    private final FindingCommentService commentService;
    private final FindingCommentRevisionCsvExporter csvExporter;

    public FindingCommentHistoryExportController(
            FindingCommentService commentService,
            FindingCommentRevisionCsvExporter csvExporter) {
        this.commentService = commentService;
        this.csvExporter = csvExporter;
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Exportar el historial de un comentario", description = "Descarga en CSV las revisiones del comentario indicado")
    public ResponseEntity<byte[]> exportHistory(
            @PathVariable("findingId") UUID findingId,
            @PathVariable("commentId") UUID commentId) {
        String csv = csvExporter.toCsv(
                commentService.findHistoryForExport(findingId, commentId));

        byte[] content = csv.getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"comment-history-"
                                + commentId
                                + ".csv\"")
                .body(content);
    }
}