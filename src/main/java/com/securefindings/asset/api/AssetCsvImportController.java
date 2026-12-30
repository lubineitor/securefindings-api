package com.securefindings.asset.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.securefindings.api.error.GlobalExceptionHandler.ApiErrorResponse;
import com.securefindings.asset.application.AssetCsvImportService;

import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/assets")
@Tag(name = "Activos", description = "Inventario de activos por organización")
@SecurityRequirement(name = "bearerAuth")
public class AssetCsvImportController {

    private static final byte[] CSV_TEMPLATE = ("name,identifier,type,environment,criticality\r\n")
            .getBytes(StandardCharsets.UTF_8);

    private final AssetCsvImportService importService;

    public AssetCsvImportController(AssetCsvImportService importService) {
        this.importService = importService;
    }

    @GetMapping(value = "/import/template", produces = "text/csv")
    @Operation(summary = "Descargar la plantilla CSV de activos", description = "Descarga la cabecera aceptada por el endpoint de importación")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plantilla CSV descargada"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos")
    })
    public ResponseEntity<byte[]> downloadTemplate() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"assets-import-template.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(CSV_TEMPLATE.clone());
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Importar activos desde CSV", description = "Permite validar el fichero con dryRun=true antes de crear los activos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Validación previa completada sin crear activos", content = @Content(mediaType = "application/json", schema = @Schema(implementation = AssetCsvImportResponse.class))),
            @ApiResponse(responseCode = "201", description = "Activos importados", content = @Content(mediaType = "application/json", schema = @Schema(implementation = AssetCsvImportResponse.class))),
            @ApiResponse(responseCode = "422", description = "El fichero contiene filas no válidas", content = @Content(mediaType = "application/json", schema = @Schema(implementation = AssetCsvImportResponse.class))),
            @ApiResponse(responseCode = "400", description = "Petición multipart no válida"),
            @ApiResponse(responseCode = "401", description = "Token ausente o inválido"),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene permisos"),
            @ApiResponse(responseCode = "413", description = "El fichero supera los 5 MiB"),
            @ApiResponse(responseCode = "429", description = "Se ha superado el límite de peticiones", headers = {
                    @Header(name = "Retry-After", description = "Segundos que deben transcurrir antes de reintentar", schema = @Schema(type = "integer", format = "int64")),
                    @Header(name = "X-RateLimit-Limit", description = "Capacidad máxima del cubo de tokens", schema = @Schema(type = "integer", format = "int32")),
                    @Header(name = "X-RateLimit-Remaining", description = "Tokens enteros disponibles", schema = @Schema(type = "integer", format = "int32")),
                    @Header(name = "X-RateLimit-Reset", description = "Instante Unix en que el cubo volverá a estar lleno", schema = @Schema(type = "integer", format = "int64"))
            }, content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AssetCsvImportResponse> importCsv(
            @Parameter(description = "CSV UTF-8 de hasta 5 MiB y 1.000 filas", required = true) @RequestPart("file") MultipartFile file,

            @Parameter(description = "Valida el fichero sin guardar activos") @RequestParam(name = "dryRun", defaultValue = "false") boolean dryRun) {

        final byte[] csvBytes;

        try {
            csvBytes = file.getBytes();
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "No se pudo leer el fichero CSV",
                    exception);
        }

        AssetCsvImportResponse response = importService.importCsv(
                csvBytes,
                dryRun);

        if (!response.errors().isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.UNPROCESSABLE_CONTENT)
                    .body(response);
        }

        if (response.dryRun()) {
            return ResponseEntity.ok(response);
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
