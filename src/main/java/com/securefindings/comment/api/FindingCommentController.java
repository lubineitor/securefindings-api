package com.securefindings.comment.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.api.error.GlobalExceptionHandler.ApiErrorResponse;
import com.securefindings.comment.application.FindingCommentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/v1/findings/{findingId}/comments")
@Tag(name = "Comentarios", description = "Comentarios asociados a los hallazgos")
@SecurityRequirement(name = "bearerAuth")
public class FindingCommentController {

        private final FindingCommentService commentService;

        public FindingCommentController(FindingCommentService commentService) {
                this.commentService = commentService;
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Operation(summary = "Crear un comentario", description = "Añade un comentario al hallazgo indicado")
        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        public FindingCommentResponse create(
                        @PathVariable("findingId") UUID findingId,
                        @Valid @RequestBody CreateFindingCommentRequest request) {
                return FindingCommentResponse.from(
                                commentService.create(findingId, request.content()));
        }

        @PutMapping("/{commentId}")
        @Operation(summary = "Editar un comentario", description = "Permite editar el comentario a su autor o a un administrador")
        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        public FindingCommentResponse update(
                        @PathVariable("findingId") UUID findingId,
                        @PathVariable("commentId") UUID commentId,
                        @Valid @RequestBody UpdateFindingCommentRequest request) {
                return FindingCommentResponse.from(
                                commentService.update(
                                                findingId,
                                                commentId,
                                                request.content()));
        }

        @GetMapping
        @Operation(summary = "Consultar comentarios", description = "Devuelve los comentarios paginados y ordenados cronológicamente")
        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        public FindingCommentPageResponse findPage(
                        @PathVariable("findingId") UUID findingId,
                        @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
                        @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
                return FindingCommentPageResponse.from(
                                commentService.findPageByFindingId(findingId, page, size));
        }

        @GetMapping("/{commentId}/history")
        @Operation(summary = "Consultar el historial de un comentario", description = "Devuelve las ediciones del comentario en orden cronológico")
        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
        public FindingCommentRevisionPageResponse findHistory(
                        @PathVariable("findingId") UUID findingId,
                        @PathVariable("commentId") UUID commentId,
                        @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
                        @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
                return FindingCommentRevisionPageResponse.from(
                                commentService.findHistory(
                                                findingId,
                                                commentId,
                                                page,
                                                size));
        }
}