package com.securefindings.security;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springdoc.core.customizers.OpenApiCustomizer;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.headers.Header;

@Configuration
@OpenAPIDefinition(info = @Info(title = "SecureFindings API", version = "v1", description = "API para gestionar hallazgos de seguridad"), security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT", in = SecuritySchemeIn.HEADER)
public class OpenApiConfig {

    private static final String API_PREFIX = "/api/v1/";
    private static final String HEALTH_PATH = "/api/v1/health";

    @Bean
    OpenApiCustomizer rateLimitResponseCustomizer() {
        return this::customizeRateLimitResponses;
    }

    void customizeRateLimitResponses(OpenAPI openApi) {
        if (openApi.getPaths() == null) {
            return;
        }

        openApi.getPaths().forEach((path, pathItem) -> {
            if (!path.startsWith(API_PREFIX) || HEALTH_PATH.equals(path)) {
                return;
            }

            pathItem.readOperations().forEach(this::addRateLimitResponse);
        });
    }

    private void addRateLimitResponse(Operation operation) {
        ApiResponses responses = operation.getResponses();

        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }

        ApiResponse response = responses.get("429");

        if (response == null) {
            response = new ApiResponse();
            responses.addApiResponse("429", response);
        }

        response.setDescription("Se ha superado el límite de peticiones");
        addRateLimitHeaders(response);
        addRateLimitErrorContent(
                response,
                "RATE_LIMIT_EXCEEDED",
                "Se ha superado el límite de peticiones");
        addRateLimitUnavailableResponse(responses);
    }

    private void addRateLimitUnavailableResponse(ApiResponses responses) {
        ApiResponse response = responses.get("503");

        if (response == null) {
            response = new ApiResponse();
            responses.addApiResponse("503", response);
        }

        response.setDescription(
                "El servicio de limitación de peticiones no está disponible");

        Map<String, Header> headers = response.getHeaders();

        if (headers == null) {
            headers = new LinkedHashMap<>();
            response.setHeaders(headers);
        }

        headers.put(
                "Retry-After",
                integerHeader(
                        "Segundos que deben transcurrir antes de reintentar",
                        "int64"));
        headers.put(
                "Cache-Control",
                new Header()
                        .description("Directiva de caché de la respuesta")
                        .schema(new StringSchema().example("no-store")));

        addRateLimitErrorContent(
                response,
                "RATE_LIMIT_UNAVAILABLE",
                "El servicio de limitación de peticiones no está disponible");
    }

    private void addRateLimitHeaders(ApiResponse response) {
        Map<String, Header> headers = response.getHeaders();

        if (headers == null) {
            headers = new LinkedHashMap<>();
            response.setHeaders(headers);
        }

        headers.put(
                "Retry-After",
                integerHeader(
                        "Segundos que deben transcurrir antes de reintentar",
                        "int64"));
        headers.put(
                "X-RateLimit-Limit",
                integerHeader(
                        "Capacidad máxima del cubo de tokens",
                        "int32"));
        headers.put(
                "X-RateLimit-Remaining",
                integerHeader(
                        "Tokens enteros disponibles",
                        "int32"));
        headers.put(
                "X-RateLimit-Reset",
                integerHeader(
                        "Instante Unix, en segundos, de reposición completa",
                        "int64"));
        headers.put(
                "Cache-Control",
                new Header()
                        .description("Directiva de caché de la respuesta")
                        .schema(new StringSchema().example("no-store")));
    }

    private Header integerHeader(String description, String format) {
        return new Header()
                .description(description)
                .schema(new IntegerSchema().format(format));
    }

    private void addRateLimitErrorContent(
            ApiResponse response,
            String code,
            String message) {

        Content content = response.getContent();

        if (content != null && content.containsKey("application/json")) {
            return;
        }

        ObjectSchema errorsSchema = new ObjectSchema();
        errorsSchema.setAdditionalProperties(new StringSchema());

        ObjectSchema responseSchema = new ObjectSchema();
        responseSchema.addProperty(
                "code",
                new StringSchema().example(code));
        responseSchema.addProperty(
                "message",
                new StringSchema().example(message));
        responseSchema.addProperty("errors", errorsSchema);

        if (content == null) {
            content = new Content();
            response.setContent(content);
        }

        content.addMediaType(
                "application/json",
                new MediaType().schema(responseSchema));
    }
}
