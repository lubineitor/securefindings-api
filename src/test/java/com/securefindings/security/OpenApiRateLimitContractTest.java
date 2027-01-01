package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Set;

import org.junit.jupiter.api.Test;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.headers.Header;

class OpenApiRateLimitContractTest {

    @Test
    void deberiaDocumentarEl429YsusCabecerasEnTodasLasOperacionesDeLaApi()
            throws Exception {

        ApiResponse existingRateLimitResponse = new ApiResponse()
                .description("Descripción anterior");
        existingRateLimitResponse.addHeaderObject(
                "X-Custom",
                new Header().description("Cabecera propia"));

        Operation getFindings = new Operation()
                .responses(new ApiResponses()
                        .addApiResponse(
                                "200",
                                new ApiResponse().description("Correcto")));
        Operation postFindings = new Operation()
                .responses(new ApiResponses()
                        .addApiResponse("429", existingRateLimitResponse));

        OpenAPI openApi = new OpenAPI()
                .path(
                        "/api/v1/findings",
                        new PathItem()
                                .get(getFindings)
                                .post(postFindings))
                .path(
                        "/api/v1/health",
                        new PathItem().get(new Operation()
                                .responses(new ApiResponses())))
                .path(
                        "/actuator/health",
                        new PathItem().get(new Operation()
                                .responses(new ApiResponses())));

        new OpenApiConfig().customizeRateLimitResponses(openApi);

        ApiResponse generatedResponse = getFindings.getResponses().get("429");
        assertNotNull(generatedResponse);
        assertEquals(
                "Se ha superado el límite de peticiones",
                generatedResponse.getDescription());
        assertEquals(
                Set.of(
                        "Retry-After",
                        "X-RateLimit-Limit",
                        "X-RateLimit-Remaining",
                        "X-RateLimit-Reset",
                        "Cache-Control"),
                generatedResponse.getHeaders().keySet());
        assertEquals(
                "int64",
                generatedResponse.getHeaders()
                        .get("Retry-After")
                        .getSchema()
                        .getFormat());
        assertEquals(
                "int64",
                generatedResponse.getHeaders()
                        .get("X-RateLimit-Reset")
                        .getSchema()
                        .getFormat());
        assertEquals(
                "no-store",
                generatedResponse.getHeaders()
                        .get("Cache-Control")
                        .getSchema()
                        .getExample());

        Content responseContent = generatedResponse.getContent();
        assertNotNull(responseContent);
        assertEquals(
                "object",
                responseContent.get("application/json").getSchema().getType());
        assertNotNull(responseContent.get("application/json")
                .getSchema()
                .getProperties()
                .get("code"));
        assertNotNull(responseContent.get("application/json")
                .getSchema()
                .getProperties()
                .get("message"));
        assertNotNull(responseContent.get("application/json")
                .getSchema()
                .getProperties()
                .get("errors"));

        ApiResponse unavailableResponse = getFindings.getResponses().get("503");
        assertNotNull(unavailableResponse);
        assertEquals(
                "El servicio de limitación de peticiones no está disponible",
                unavailableResponse.getDescription());
        assertEquals(
                Set.of("Retry-After", "Cache-Control"),
                unavailableResponse.getHeaders().keySet());
        assertEquals(
                "int64",
                unavailableResponse.getHeaders()
                        .get("Retry-After")
                        .getSchema()
                        .getFormat());
        assertEquals(
                "string",
                unavailableResponse.getHeaders()
                        .get("Cache-Control")
                        .getSchema()
                        .getType());
        assertNotNull(unavailableResponse.getContent()
                .get("application/json")
                .getSchema()
                .getProperties()
                .get("code"));

        ApiResponse documentedResponse = postFindings.getResponses().get("429");
        assertNotNull(documentedResponse.getHeaders().get("X-Custom"));
        assertNotNull(documentedResponse.getHeaders().get("Retry-After"));

        assertNull(openApi.getPaths()
                .get("/api/v1/health")
                .getGet()
                .getResponses()
                .get("429"));
        assertNull(openApi.getPaths()
                .get("/api/v1/health")
                .getGet()
                .getResponses()
                .get("503"));
        assertNull(openApi.getPaths()
                .get("/actuator/health")
                .getGet()
                .getResponses()
                .get("429"));
        assertNull(openApi.getPaths()
                .get("/actuator/health")
                .getGet()
                .getResponses()
                .get("503"));
    }
}
