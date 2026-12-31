package com.securefindings.security;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record RateLimitEndpointRule(
        String method,
        String path,
        int maxRequests,
        Duration window) {

    private static final Pattern PATH_VARIABLE_SEGMENT =
            Pattern.compile("\\{[A-Za-z][A-Za-z0-9]*\\}");

    public RateLimitEndpointRule {
        method = Objects.requireNonNull(method, "El método no puede ser nulo")
                .trim()
                .toUpperCase(Locale.ROOT);
        path = Objects.requireNonNull(path, "La ruta no puede ser nula").trim();

        if (!method.matches("[A-Z]+")) {
            throw new IllegalArgumentException(
                    "El método del límite por endpoint no tiene un formato válido");
        }

        if (!isValidPath(path)) {
            throw new IllegalArgumentException(
                    "La ruta del límite por endpoint debe ser de la API y usar una ruta exacta "
                    + "o variables de segmento sin comodines");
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
        if (requestMethod == null
                || requestPath == null
                || !method.equalsIgnoreCase(requestMethod)) {
            return false;
        }

        String[] configuredSegments = path.split("/", -1);
        String[] requestSegments = requestPath.split("/", -1);

        if (configuredSegments.length != requestSegments.length) {
            return false;
        }

        for (int index = 0; index < configuredSegments.length; index++) {
            String configuredSegment = configuredSegments[index];
            String requestSegment = requestSegments[index];

            if (isPathVariableSegment(configuredSegment)) {
                if (requestSegment.isEmpty()) {
                    return false;
                }
            } else if (!configuredSegment.equals(requestSegment)) {
                return false;
            }
        }

        return true;
    }

    private static boolean isValidPath(String path) {
        if (!path.startsWith("/api/v1/")
                || "/api/v1/health".equals(path)
                || path.contains("*")
                || path.contains("?")
                || path.contains("#")
                || path.contains("//")) {
            return false;
        }

        for (String segment : path.split("/", -1)) {
            if ((segment.contains("{") || segment.contains("}"))
                    && !isPathVariableSegment(segment)) {
                return false;
            }
        }

        return true;
    }

    private static boolean isPathVariableSegment(String segment) {
        return PATH_VARIABLE_SEGMENT.matcher(segment).matches();
    }
}
