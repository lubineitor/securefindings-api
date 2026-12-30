package com.securefindings.security;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

public record RateLimitEndpointRule(
        String method,
        String path,
        int maxRequests,
        Duration window) {

    public RateLimitEndpointRule {
        method = Objects.requireNonNull(method, "El método no puede ser nulo")
                .trim()
                .toUpperCase(Locale.ROOT);
        path = Objects.requireNonNull(path, "La ruta no puede ser nula").trim();

        if (!method.matches("[A-Z]+")) {
            throw new IllegalArgumentException(
                    "El método del límite por endpoint no tiene un formato válido");
        }

        if (!path.startsWith("/api/v1/")
                || "/api/v1/health".equals(path)
                || path.contains("*")
                || path.contains("?")
                || path.contains("#")) {
            throw new IllegalArgumentException(
                    "La ruta del límite por endpoint debe ser una ruta exacta de la API");
        }

        if (maxRequests < 1) {
            throw new IllegalArgumentException(
                    "El número máximo de peticiones del endpoint debe ser mayor que cero");
        }

        Objects.requireNonNull(
                window,
                "La ventana del límite por endpoint no puede ser nula");

        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException(
                    "La ventana del límite por endpoint debe ser positiva");
        }

        long windowMillis;

        try {
            windowMillis = window.toMillis();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "La ventana del límite por endpoint es demasiado grande",
                    exception);
        }

        if (windowMillis < 1) {
            throw new IllegalArgumentException(
                    "La ventana del límite por endpoint debe ser de al menos un milisegundo");
        }
    }

    public boolean matches(String requestMethod, String requestPath) {
        return requestMethod != null
                && requestPath != null
                && method.equalsIgnoreCase(requestMethod)
                && path.equals(requestPath);
    }
}
