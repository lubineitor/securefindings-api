package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

class RequestBodyLimitFilterTest {

    private static final long MAX_BYTES = 8;

    private final RequestBodyLimitFilter filter = new RequestBodyLimitFilter(MAX_BYTES);

    @Test
    void deberiaRechazarUnJsonQueSuperaElLimiteDeclarado()
            throws Exception {

        MockHttpServletRequest request = jsonRequest("123456789");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) -> chainCalled.set(true));

        assertEquals(413, response.getStatus());
        assertFalse(chainCalled.get());
        assertTrue(response.getContentAsString()
                .contains("\"REQUEST_BODY_TOO_LARGE\""));
        assertTrue(response.getContentAsString()
                .contains("\"maxBytes\": \"8\""));
    }

    @Test
    void deberiaRechazarUnJsonSinContentLengthQueSuperaElLimite()
            throws Exception {

        MockHttpServletRequest request = jsonRequest("123456789");
        HttpServletRequest requestWithoutContentLength = new HttpServletRequestWrapper(request) {
            @Override
            public int getContentLength() {
                return -1;
            }

            @Override
            public long getContentLengthLong() {
                return -1;
            }
        };

        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(
                requestWithoutContentLength,
                response,
                (servletRequest, servletResponse) -> chainCalled.set(true));

        assertEquals(413, response.getStatus());
        assertFalse(chainCalled.get());
        assertTrue(response.getContentAsString()
                .contains("\"REQUEST_BODY_TOO_LARGE\""));
    }

    @Test
    void deberiaPermitirUnJsonDelTamañoMaximo()
            throws Exception {

        String requestBody = "12345678";
        MockHttpServletRequest request = jsonRequest(requestBody);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<byte[]> receivedBody = new AtomicReference<>();

        filter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) -> {
                    HttpServletRequest httpRequest = (HttpServletRequest) servletRequest;
                    receivedBody.set(
                            httpRequest.getInputStream()
                                    .readAllBytes());
                });

        assertEquals(200, response.getStatus());
        assertArrayEquals(
                requestBody.getBytes(StandardCharsets.UTF_8),
                receivedBody.get());
    }

    @Test
    void deberiaDejarElLimiteMultipartAlConfiguradorDeSpring()
            throws Exception {

        MockHttpServletRequest request = jsonRequest("123456789");
        request.setContentType(
                "multipart/form-data; boundary=securefindings");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(
                request,
                response,
                (servletRequest, servletResponse) -> chainCalled.set(true));

        assertTrue(chainCalled.get());
        assertEquals(200, response.getStatus());
    }

    private MockHttpServletRequest jsonRequest(String body) {
        byte[] content = body.getBytes(StandardCharsets.UTF_8);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setRequestURI("/api/v1/findings");
        request.setContentType(MediaType.APPLICATION_JSON_VALUE);
        request.setContent(content);

        return request;
    }
}