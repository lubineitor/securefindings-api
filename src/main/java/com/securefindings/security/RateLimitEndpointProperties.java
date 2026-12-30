package com.securefindings.security;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "securefindings.rate-limit.endpoint")
public record RateLimitEndpointProperties(List<RateLimitEndpointRule> rules) {

    public RateLimitEndpointProperties {
        rules = rules == null ? List.of() : List.copyOf(rules);

        Set<String> configuredEndpoints = new HashSet<>();

        for (RateLimitEndpointRule rule : rules) {
            String endpoint = rule.method() + " " + rule.path();

            if (!configuredEndpoints.add(endpoint)) {
                throw new IllegalArgumentException(
                        "No se puede configurar dos veces el mismo límite por endpoint");
            }
        }
    }

    public Optional<RateLimitEndpointRule> findRule(
            String method,
            String path) {

        return rules.stream()
                .filter(rule -> rule.matches(method, path))
                .findFirst();
    }

    public static RateLimitEndpointProperties empty() {
        return new RateLimitEndpointProperties(List.of());
    }
}
