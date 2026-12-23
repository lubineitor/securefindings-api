package com.securefindings.finding.api;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.securefindings.api.error.GlobalExceptionHandler.ApiErrorResponse;
import com.securefindings.finding.application.FindingService;
import com.securefindings.finding.domain.Finding;
import com.securefindings.finding.domain.FindingOverdueSummary;
import com.securefindings.finding.domain.FindingSeverity;
import com.securefindings.finding.domain.FindingStatus;
import com.securefindings.finding.domain.FindingSummary;
import com.securefindings.finding.domain.FindingTrend;
import com.securefindings.finding.domain.FindingTrendInterval;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/findings")
@Tag(name = "Hallazgos", description = "Operaciones para gestionar hallazgos de seguridad")
@SecurityRequirement(name = "bearerAuth")
public class FindingController {

        private final FindingService findingService;
        private final FindingCsvExporter findingCsvExporter;

        public FindingController(
                        FindingService findingService,
                        FindingCsvExporter findingCsvExporter) {
                this.findingService = findingService;
                this.findingCsvExporter = findingCsvExporter;
        }

        @GetMapping
        @Operation(summary = "Listar hallazgos", description = "Devuelve una página de hallazgos con filtros opcionales, búsqueda textual y ordenación")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Hallazgos recuperados correctamente", content = @Content(mediaType = "application/json", schema = @Schema(implementation = FindingPageResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Los parámetros enviados no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public FindingPageResponse findAll(
                        @Parameter(description = "Número de página. Empieza en 0", example = "0", in = ParameterIn.QUERY) @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,

                        @Parameter(description = "Número máximo de elementos por página", example = "20", in = ParameterIn.QUERY) @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,

                        @Parameter(description = "Texto que se buscará en título y descripción", example = "SQL Injection", in = ParameterIn.QUERY) @RequestParam(name = "q", required = false) @Size(max = 100) String searchTerm,

                        @Parameter(description = "Filtrar por severidad", example = "HIGH", in = ParameterIn.QUERY) @RequestParam(name = "severity", required = false) FindingSeverity severity,

                        @Parameter(description = "Filtrar por estado", example = "OPEN", in = ParameterIn.QUERY) @RequestParam(name = "status", required = false) FindingStatus status,

                        @Parameter(description = "Campo por el que ordenar", example = "dueAt", in = ParameterIn.QUERY) @RequestParam(name = "sortBy", defaultValue = "createdAt") @Pattern(regexp = "createdAt|updatedAt|dueAt|title|severity|status", flags = Pattern.Flag.CASE_INSENSITIVE, message = "El campo de ordenación no está permitido") String sortBy,

                        @Parameter(description = "Dirección de ordenación", example = "DESC", in = ParameterIn.QUERY) @RequestParam(name = "direction", defaultValue = "DESC") @Pattern(regexp = "ASC|DESC", flags = Pattern.Flag.CASE_INSENSITIVE, message = "La dirección de ordenación no está permitida") String direction,

                        @Parameter(description = "Fecha de creación inicial inclusiva, en formato ISO-8601", example = "2026-10-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "createdFrom", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant createdFrom,

                        @Parameter(description = "Fecha de creación final inclusiva, en formato ISO-8601", example = "2026-10-17T23:59:59Z", in = ParameterIn.QUERY) @RequestParam(name = "createdTo", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant createdTo,

                        @Parameter(description = "Fecha límite inicial inclusiva, en formato ISO-8601", example = "2026-10-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "dueAtFrom", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant dueAtFrom,

                        @Parameter(description = "Fecha límite final inclusiva, en formato ISO-8601", example = "2026-10-17T23:59:59Z", in = ParameterIn.QUERY) @RequestParam(name = "dueAtTo", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant dueAtTo,

                        @Parameter(description = "Filtrar por identificador de activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

                if (createdFrom != null
                                && createdTo != null
                                && createdFrom.isAfter(createdTo)) {
                        throw new IllegalArgumentException(
                                        "createdFrom debe ser anterior o igual a createdTo");
                }

                if (dueAtFrom != null
                                && dueAtTo != null
                                && dueAtFrom.isAfter(dueAtTo)) {
                        throw new IllegalArgumentException(
                                        "dueAtFrom debe ser anterior o igual a dueAtTo");
                }

                Page<Finding> findingPage;

                if (dueAtFrom != null || dueAtTo != null) {
                        findingPage = findingService.findPage(
                                        page,
                                        size,
                                        searchTerm,
                                        severity,
                                        status,
                                        FindingSortField.from(sortBy),
                                        FindingSortDirection.from(direction),
                                        createdFrom,
                                        createdTo,
                                        assetId,
                                        dueAtFrom,
                                        dueAtTo);
                } else if (assetId != null) {
                        findingPage = findingService.findPage(
                                        page,
                                        size,
                                        searchTerm,
                                        severity,
                                        status,
                                        FindingSortField.from(sortBy),
                                        FindingSortDirection.from(direction),
                                        createdFrom,
                                        createdTo,
                                        assetId);
                } else if (createdFrom == null && createdTo == null) {
                        findingPage = findingService.findPage(
                                        page,
                                        size,
                                        searchTerm,
                                        severity,
                                        status,
                                        FindingSortField.from(sortBy),
                                        FindingSortDirection.from(direction));
                } else {
                        findingPage = findingService.findPage(
                                        page,
                                        size,
                                        searchTerm,
                                        severity,
                                        status,
                                        FindingSortField.from(sortBy),
                                        FindingSortDirection.from(direction),
                                        createdFrom,
                                        createdTo);
                }

                return FindingPageResponse.from(findingPage);
        }

        @GetMapping("/trends")
        @Operation(summary = "Consultar tendencias de hallazgos", description = "Agrupa por severidad los hallazgos creados en cada periodo UTC")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Tendencia recuperada correctamente"),
                        @ApiResponse(responseCode = "400", description = "El rango, intervalo o los parámetros no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
        })
        public FindingTrend getTrends(
                        @Parameter(description = "Fecha inicial inclusiva en ISO-8601", example = "2026-01-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "from") @DateTimeFormat(iso = ISO.DATE_TIME) Instant from,

                        @Parameter(description = "Fecha final exclusiva en ISO-8601", example = "2026-02-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "to") @DateTimeFormat(iso = ISO.DATE_TIME) Instant to,

                        @Parameter(description = "Intervalo de agrupación: DAY, WEEK o MONTH", example = "DAY", in = ParameterIn.QUERY) @RequestParam(name = "interval", defaultValue = "DAY") FindingTrendInterval interval,

                        @Parameter(description = "Filtrar por identificador del activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

                return findingService.getTrend(from, to, interval, assetId);
        }

        @GetMapping("/summary")
        @Operation(summary = "Consultar el resumen de hallazgos", description = "Devuelve el total de hallazgos de la organización actual agrupados por estado y severidad")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Resumen recuperado correctamente", content = @Content(mediaType = "application/json", schema = @Schema(implementation = FindingSummary.class))),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public FindingSummary getSummary(
                        @Parameter(description = "Fecha inicial inclusiva en formato ISO-8601", example = "2026-10-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "createdFrom", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant createdFrom,

                        @Parameter(description = "Fecha final inclusiva en formato ISO-8601", example = "2026-10-19T23:59:59Z", in = ParameterIn.QUERY) @RequestParam(name = "createdTo", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant createdTo,

                        @Parameter(description = "Filtrar por identificador del activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

                return findingService.getSummary(createdFrom, createdTo, assetId);
        }

        @GetMapping(value = "/export", produces = "text/csv")
        @Operation(summary = "Exportar hallazgos a CSV", description = "Exporta los hallazgos de la organización actual aplicando los filtros disponibles")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Archivo CSV generado", content = @Content(mediaType = "text/csv")),
                        @ApiResponse(responseCode = "400", description = "Los parámetros enviados no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "413", description = "La exportación supera el límite de filas", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public ResponseEntity<byte[]> exportCsv(
                        @Parameter(description = "Texto que se buscará en título y descripción", example = "SQL Injection", in = ParameterIn.QUERY) @RequestParam(name = "q", required = false) @Size(max = 100) String searchTerm,

                        @Parameter(description = "Filtrar por severidad", example = "HIGH", in = ParameterIn.QUERY) @RequestParam(name = "severity", required = false) FindingSeverity severity,

                        @Parameter(description = "Filtrar por estado", example = "OPEN", in = ParameterIn.QUERY) @RequestParam(name = "status", required = false) FindingStatus status,

                        @Parameter(description = "Campo por el que ordenar", example = "dueAt", in = ParameterIn.QUERY) @RequestParam(name = "sortBy", defaultValue = "createdAt") @Pattern(regexp = "createdAt|updatedAt|dueAt|title|severity|status", flags = Pattern.Flag.CASE_INSENSITIVE, message = "El campo de ordenación no está permitido") String sortBy,

                        @Parameter(description = "Dirección de ordenación", example = "DESC", in = ParameterIn.QUERY) @RequestParam(name = "direction", defaultValue = "DESC") @Pattern(regexp = "ASC|DESC", flags = Pattern.Flag.CASE_INSENSITIVE, message = "La dirección de ordenación no está permitida") String direction,

                        @Parameter(description = "Fecha de creación inicial inclusiva, en formato ISO-8601", example = "2026-10-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "createdFrom", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant createdFrom,

                        @Parameter(description = "Fecha de creación final inclusiva, en formato ISO-8601", example = "2026-10-19T23:59:59Z", in = ParameterIn.QUERY) @RequestParam(name = "createdTo", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant createdTo,

                        @Parameter(description = "Fecha límite inicial inclusiva, en formato ISO-8601", example = "2026-10-01T00:00:00Z", in = ParameterIn.QUERY) @RequestParam(name = "dueAtFrom", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant dueAtFrom,

                        @Parameter(description = "Fecha límite final inclusiva, en formato ISO-8601", example = "2026-10-19T23:59:59Z", in = ParameterIn.QUERY) @RequestParam(name = "dueAtTo", required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant dueAtTo,

                        @Parameter(description = "Filtrar por identificador del activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

                if (createdFrom != null
                                && createdTo != null
                                && createdFrom.isAfter(createdTo)) {
                        throw new IllegalArgumentException(
                                        "createdFrom debe ser anterior o igual a createdTo");
                }

                if (dueAtFrom != null
                                && dueAtTo != null
                                && dueAtFrom.isAfter(dueAtTo)) {
                        throw new IllegalArgumentException(
                                        "dueAtFrom debe ser anterior o igual a dueAtTo");
                }

                List<Finding> findings = findingService.findForExport(
                                searchTerm,
                                severity,
                                status,
                                createdFrom,
                                createdTo,
                                assetId,
                                dueAtFrom,
                                dueAtTo,
                                FindingSortField.from(sortBy),
                                FindingSortDirection.from(direction));

                byte[] csv = findingCsvExporter.toCsv(findings)
                                .getBytes(StandardCharsets.UTF_8);

                return ResponseEntity.ok()
                                .contentType(new MediaType(
                                                "text",
                                                "csv",
                                                StandardCharsets.UTF_8))
                                .header(
                                                HttpHeaders.CONTENT_DISPOSITION,
                                                "attachment; filename=\"securefindings.csv\"")
                                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                                .body(csv);
        }

        @GetMapping("/{id}")
        @Operation(summary = "Obtener un hallazgo", description = "Devuelve un hallazgo mediante su identificador")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Hallazgo encontrado", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Finding.class))),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "404", description = "El hallazgo no existe"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public Finding findById(
                        @Parameter(description = "Identificador del hallazgo", example = "3bfa1ad2-eee1-4ea5-ba7c-16b47d1da147", required = true) @PathVariable UUID id) {

                return findingService.getById(id);
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Operation(summary = "Crear un hallazgo", description = "Crea un nuevo hallazgo de seguridad")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Hallazgo creado correctamente", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Finding.class))),
                        @ApiResponse(responseCode = "400", description = "Los datos enviados no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public Finding create(
                        @Valid @RequestBody CreateFindingRequest request) {

                return findingService.create(
                                request.title(),
                                request.description(),
                                request.severity(),
                                request.assetId(),
                                request.dueAt());
        }

        @PatchMapping("/{id}/status")
        @Operation(summary = "Actualizar el estado", description = "Cambia el estado de un hallazgo y registra en auditoría el motivo opcional (entre 10 y 500 caracteres)")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Estado actualizado correctamente", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Finding.class))),
                        @ApiResponse(responseCode = "400", description = "El estado enviado no es válido"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "404", description = "El hallazgo no existe"),
                        @ApiResponse(responseCode = "409", description = "La transición de estado no está permitida"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public Finding updateStatus(
                        @Parameter(description = "Identificador del hallazgo", required = true) @PathVariable UUID id,

                        @Valid @RequestBody UpdateFindingStatusRequest request) {

                if (request.reason() == null) {
                        return findingService.updateStatus(id, request.status());
                }

                return findingService.updateStatus(
                                id,
                                request.status(),
                                request.reason());
        }

        @PatchMapping("/{id}/asset")
        @Operation(summary = "Asociar un activo a un hallazgo", description = "Asocia un activo de la organización actual al hallazgo")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Activo asociado correctamente", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Finding.class))),
                        @ApiResponse(responseCode = "400", description = "El identificador del activo no es válido"),
                        @ApiResponse(responseCode = "404", description = "El hallazgo o el activo no existe en la organización"),
                        @ApiResponse(responseCode = "409", description = "El activo está archivado")
        })
        public Finding updateAsset(
                        @Parameter(description = "Identificador del hallazgo", required = true) @PathVariable UUID id,

                        @Valid @RequestBody UpdateFindingAssetRequest request) {

                return findingService.updateAsset(id, request.assetId());
        }

        @DeleteMapping("/{id}/asset")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Desvincular el activo de un hallazgo", description = "Elimina la asociación entre el hallazgo y su activo")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Activo desvinculado correctamente"),
                        @ApiResponse(responseCode = "404", description = "El hallazgo no existe en la organización")
        })
        public void removeAsset(
                        @Parameter(description = "Identificador del hallazgo", required = true) @PathVariable UUID id) {

                findingService.updateAsset(id, null);
        }

        @PutMapping("/{id}")
        @Operation(summary = "Actualizar un hallazgo", description = "Actualiza los datos de un hallazgo y registra la operación en auditoría")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Hallazgo actualizado correctamente", content = @Content(mediaType = "application/json", schema = @Schema(implementation = Finding.class))),
                        @ApiResponse(responseCode = "400", description = "Los datos enviados no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "404", description = "El hallazgo no existe"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public Finding update(
                        @Parameter(description = "Identificador del hallazgo", required = true) @PathVariable UUID id,

                        @Valid @RequestBody UpdateFindingRequest request) {

                return findingService.update(
                                id,
                                request.title(),
                                request.description(),
                                request.severity(),
                                request.dueAt());
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Eliminar un hallazgo", description = "Elimina un hallazgo y conserva su evento de auditoría")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Hallazgo eliminado correctamente"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "Solo un usuario ADMIN puede eliminar"),
                        @ApiResponse(responseCode = "404", description = "El hallazgo no existe"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                                        @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                                        @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                                        @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
                        }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
        })
        public void delete(
                        @Parameter(description = "Identificador del hallazgo", required = true) @PathVariable UUID id) {

                findingService.deleteById(id);
        }

        @GetMapping("/overdue/summary")
        @Operation(summary = "Consultar el resumen de hallazgos vencidos", description = "Devuelve los hallazgos vencidos de la organización actual agrupados por estado y severidad")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Resumen recuperado correctamente"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
        })
        public FindingOverdueSummary getOverdueSummary() {
                return findingService.getOverdueSummary();
        }

        @GetMapping("/overdue")
        @Operation(summary = "Consultar hallazgos vencidos", description = "Devuelve hallazgos vencidos de la organización actual que siguen abiertos o en curso, con filtros opcionales por severidad y activo")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Hallazgos vencidos recuperados"),
                        @ApiResponse(responseCode = "400", description = "Los parámetros de paginación o filtros no son válidos"),
                        @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
                        @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
                        @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones")
        })
        public FindingPageResponse findOverdue(
                        @Parameter(description = "Número de página. Empieza en 0", example = "0", in = ParameterIn.QUERY) @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,

                        @Parameter(description = "Elementos por página, entre 1 y 100", example = "20", in = ParameterIn.QUERY) @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,

                        @Parameter(description = "Filtra por severidad", example = "HIGH", in = ParameterIn.QUERY) @RequestParam(name = "severity", required = false) FindingSeverity severity,

                        @Parameter(description = "Filtra por identificador de activo", in = ParameterIn.QUERY) @RequestParam(name = "assetId", required = false) UUID assetId) {

                if (severity != null || assetId != null) {
                        return FindingPageResponse.from(
                                        findingService.findOverduePage(
                                                        page,
                                                        size,
                                                        severity,
                                                        assetId));
                }

                return FindingPageResponse.from(
                                findingService.findOverduePage(page, size));
        }
}
