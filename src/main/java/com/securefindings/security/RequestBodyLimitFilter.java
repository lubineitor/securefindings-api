package com.securefindings.security;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

public final class RequestBodyLimitFilter extends OncePerRequestFilter {

    private static final int READ_BUFFER_BYTES = 8_192;
    private static final long MAX_CONFIGURABLE_BYTES = 1_048_576L;

    private final long maxBytes;

    public RequestBodyLimitFilter(long maxBytes) {
        if (maxBytes < 1 || maxBytes > MAX_CONFIGURABLE_BYTES) {
            throw new IllegalArgumentException(
                    "El límite debe estar entre 1 y "
                            + MAX_CONFIGURABLE_BYTES
                            + " bytes");
        }

        this.maxBytes = maxBytes;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        if (isMultipart(request) || !isJson(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        if (request.getContentLengthLong() > maxBytes) {
            writeTooLargeResponse(response);
            return;
        }

        byte[] body = readBodyWithinLimit(request);

        if (body == null) {
            writeTooLargeResponse(response);
            return;
        }

        filterChain.doFilter(
                new CachedBodyHttpServletRequest(request, body),
                response);
    }

    private byte[] readBodyWithinLimit(HttpServletRequest request)
            throws IOException {

        ServletInputStream inputStream = request.getInputStream();
        ByteArrayOutputStream body = new ByteArrayOutputStream(
                (int) Math.min(maxBytes, READ_BUFFER_BYTES));
        byte[] buffer = new byte[READ_BUFFER_BYTES];
        long bytesRead = 0;
        long maximumBytesToRead = maxBytes + 1;

        while (bytesRead < maximumBytesToRead) {
            int requestedBytes = (int) Math.min(
                    buffer.length,
                    maximumBytesToRead - bytesRead);

            int currentRead = inputStream.read(
                    buffer,
                    0,
                    requestedBytes);

            if (currentRead < 0) {
                return body.toByteArray();
            }

            if (currentRead == 0) {
                continue;
            }

            bytesRead += currentRead;

            if (bytesRead > maxBytes) {
                return null;
            }

            body.write(buffer, 0, currentRead);
        }

        return null;
    }

    private boolean isMultipart(HttpServletRequest request) {
        return MediaType.MULTIPART_FORM_DATA_VALUE.equals(
                normalizedMediaType(request.getContentType()));
    }

    private boolean isJson(HttpServletRequest request) {
        String mediaType = normalizedMediaType(request.getContentType());

        return MediaType.APPLICATION_JSON_VALUE.equals(mediaType)
                || (mediaType.startsWith("application/")
                        && mediaType.endsWith("+json"));
    }

    private String normalizedMediaType(String contentType) {
        if (contentType == null) {
            return "";
        }

        int parameterSeparator = contentType.indexOf(';');
        String mediaType = parameterSeparator >= 0
                ? contentType.substring(0, parameterSeparator)
                : contentType;

        return mediaType.trim().toLowerCase(Locale.ROOT);
    }

    private void writeTooLargeResponse(HttpServletResponse response)
            throws IOException {

        if (response.isCommitted()) {
            return;
        }

        response.resetBuffer();
        response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");

        response.getWriter().write("""
                {
                  "code": "REQUEST_BODY_TOO_LARGE",
                  "message": "El cuerpo JSON supera el tamaño máximo permitido",
                  "errors": {
                    "maxBytes": "%d"
                  }
                }
                """.formatted(maxBytes));
    }

    private static final class CachedBodyHttpServletRequest
            extends HttpServletRequestWrapper {

        private final byte[] body;

        private ServletInputStream inputStream;
        private BufferedReader reader;

        private CachedBodyHttpServletRequest(
                HttpServletRequest request,
                byte[] body) {

            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (reader != null) {
                throw new IllegalStateException(
                        "El cuerpo ya se está leyendo como texto");
            }

            if (inputStream == null) {
                ByteArrayInputStream cachedInput = new ByteArrayInputStream(body);

                inputStream = new ServletInputStream() {
                    @Override
                    public int read() {
                        return cachedInput.read();
                    }

                    @Override
                    public int read(
                            byte[] bytes,
                            int offset,
                            int length) {

                        return cachedInput.read(
                                bytes,
                                offset,
                                length);
                    }

                    @Override
                    public boolean isFinished() {
                        return cachedInput.available() == 0;
                    }

                    @Override
                    public boolean isReady() {
                        return true;
                    }

                    @Override
                    public void setReadListener(
                            ReadListener readListener) {

                        if (readListener == null) {
                            throw new IllegalArgumentException(
                                    "readListener es obligatorio");
                        }

                        throw new IllegalStateException(
                                "La lectura asíncrona del cuerpo no está soportada");
                    }
                };
            }

            return inputStream;
        }

        @Override
        public BufferedReader getReader() throws IOException {
            if (inputStream != null) {
                throw new IllegalStateException(
                        "El cuerpo ya se está leyendo como flujo");
            }

            if (reader == null) {
                String characterEncoding = getCharacterEncoding();

                InputStreamReader inputStreamReader = characterEncoding == null
                        ? new InputStreamReader(
                                getInputStream(),
                                StandardCharsets.UTF_8)
                        : new InputStreamReader(
                                getInputStream(),
                                characterEncoding);

                reader = new BufferedReader(inputStreamReader);
            }

            return reader;
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }
    }
}