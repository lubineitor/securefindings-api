package com.securefindings.security;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.DelegatingJwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableConfigurationProperties({
                RateLimitProperties.class,
                RateLimitEndpointProperties.class
})
public class SecurityConfig {

        @Bean
        SecurityErrorHandler securityErrorHandler() {
                return new SecurityErrorHandler();
        }

        @Bean
        RequestCorrelationFilter requestCorrelationFilter() {
                return new RequestCorrelationFilter();
        }

        @Bean
        Clock rateLimitClock() {
                return Clock.systemUTC();
        }

        @Bean
        RateLimitFilter rateLimitFilter(
                        RateLimitProperties properties,
                        RateLimitEndpointProperties endpointProperties,
                        Clock rateLimitClock,
                        ObjectProvider<RedisRateLimitStore> redisRateLimitStoreProvider,
                        ObjectProvider<RateLimitMetrics> rateLimitMetricsProvider) {

                RedisRateLimitStore redisRateLimitStore = redisRateLimitStoreProvider.getIfAvailable();

                RateLimitMetrics rateLimitMetrics = rateLimitMetricsProvider.getIfAvailable();

                if (rateLimitMetrics == null) {
                        rateLimitMetrics = RateLimitMetrics.NOOP;
                }

                return new RateLimitFilter(
                                properties,
                                rateLimitClock,
                                redisRateLimitStore,
                                rateLimitMetrics,
                                endpointProperties);
        }

        @Bean
        FilterRegistrationBean<RateLimitFilter> rateLimitFilterServletRegistration(
                        RateLimitFilter rateLimitFilter) {

                FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>();
                registration.setFilter(rateLimitFilter);
                registration.setEnabled(false);

                return registration;
        }

        @Bean
        RequestBodyLimitFilter requestBodyLimitFilter(
                        @Value("${securefindings.request-body-limit.max-bytes:262144}") long maxBytes) {

                return new RequestBodyLimitFilter(maxBytes);
        }

        @Bean
        FilterRegistrationBean<RequestBodyLimitFilter> requestBodyLimitFilterServletRegistration(
                        RequestBodyLimitFilter requestBodyLimitFilter) {

                FilterRegistrationBean<RequestBodyLimitFilter> registration = new FilterRegistrationBean<>();
                registration.setFilter(requestBodyLimitFilter);
                registration.setEnabled(false);

                return registration;
        }

        @Bean
        CorsConfigurationSource corsConfigurationSource(
                        @Value("${securefindings.cors.allowed-origins:}") String configuredOrigins) {

                List<String> allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                                .map(origin -> origin == null ? "" : origin.trim())
                                .filter(origin -> !origin.isEmpty())
                                .distinct()
                                .toList();

                if (allowedOrigins.contains("*")) {
                        throw new IllegalArgumentException(
                                        "La configuración CORS debe especificar orígenes concretos");
                }

                CorsConfiguration cors = new CorsConfiguration();
                cors.setAllowedOrigins(allowedOrigins);
                cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
                cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Request-ID"));
                cors.setExposedHeaders(List.of(
                                "X-Request-ID",
                                "Retry-After",
                                "X-RateLimit-Limit",
                                "X-RateLimit-Remaining",
                                "X-RateLimit-Reset"));
                cors.setAllowCredentials(false);
                cors.setMaxAge(600L);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/api/v1/**", cors);
                return source;
        }

        @Bean
        SecurityFilterChain securityFilterChain(
                        HttpSecurity http,
                        CorsConfigurationSource corsConfigurationSource,
                        JwtAuthenticationConverter jwtAuthenticationConverter,
                        SecurityErrorHandler securityErrorHandler,
                        RequestCorrelationFilter requestCorrelationFilter,
                        RateLimitFilter rateLimitFilter,
                        RequestBodyLimitFilter requestBodyLimitFilter)
                        throws Exception {

                http
                                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                                .csrf(csrf -> csrf
                                                .ignoringRequestMatchers("/api/v1/**"))
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(
                                                                SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(authorize -> authorize

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/",
                                                                "/index.html",
                                                                "/app.js",
                                                                "/styles.css")
                                                .permitAll()

                                                .requestMatchers(
                                                                "/api/v1/health",
                                                                "/actuator/health/liveness",
                                                                "/actuator/health/readiness",
                                                                "/livez",
                                                                "/readyz")
                                                .permitAll()

                                                .requestMatchers(
                                                                "/v3/api-docs/**",
                                                                "/swagger-ui/**",
                                                                "/swagger-ui.html")
                                                .permitAll()

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/organizations")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/organizations")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/organizations/current",
                                                                "/api/v1/organizations/current/dashboard")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/organizations/*")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.PATCH,
                                                                "/api/v1/organizations/current")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.PATCH,
                                                                "/api/v1/organizations/*")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/assets",
                                                                "/api/v1/assets/**")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/assets/import")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/assets")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.PATCH,
                                                                "/api/v1/assets/**")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.DELETE,
                                                                "/api/v1/assets/**")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/findings",
                                                                "/api/v1/findings/**")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/findings")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.PUT,
                                                                "/api/v1/findings/**")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.PATCH,
                                                                "/api/v1/findings/**")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/findings/*/comments")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.DELETE,
                                                                "/api/v1/findings/*/asset")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.DELETE,
                                                                "/api/v1/findings/**")
                                                .hasRole("ADMIN")

                                                .requestMatchers("/actuator/prometheus")
                                                .hasAnyRole("ADMIN", "METRICS_READER")

                                                .requestMatchers(
                                                                HttpMethod.DELETE,
                                                                "/api/v1/organizations/*")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/organizations/current/audit",
                                                                "/api/v1/organizations/current/audit/assets",
                                                                "/api/v1/organizations/current/audit/assets/**")
                                                .hasAnyRole("ANALYST", "ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.PATCH,
                                                                "/api/v1/organizations/*/status")
                                                .hasRole("ADMIN")

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/organizations/*/status-audit",
                                                                "/api/v1/organizations/*/status-audit/export")
                                                .hasRole("ADMIN")

                                                .anyRequest()
                                                .hasAnyRole("ANALYST", "ADMIN"))

                                .exceptionHandling(exceptionHandling -> exceptionHandling
                                                .authenticationEntryPoint(securityErrorHandler)
                                                .accessDeniedHandler(securityErrorHandler))

                                .oauth2ResourceServer(oauth2 -> oauth2
                                                .authenticationEntryPoint(securityErrorHandler)
                                                .jwt(jwt -> jwt
                                                                .jwtAuthenticationConverter(
                                                                                jwtAuthenticationConverter)))

                                .addFilterBefore(
                                                requestCorrelationFilter,
                                                BearerTokenAuthenticationFilter.class)

                                .addFilterAfter(
                                                rateLimitFilter,
                                                BearerTokenAuthenticationFilter.class)

                                .addFilterAfter(
                                                requestBodyLimitFilter,
                                                AuthorizationFilter.class)

                                .formLogin(form -> form.disable())
                                .httpBasic(basic -> basic.disable());

                return http.build();
        }

        @Bean
        JwtAuthenticationConverter jwtAuthenticationConverter() {
                JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

                converter.setJwtGrantedAuthoritiesConverter(
                                new DelegatingJwtGrantedAuthoritiesConverter(
                                                new JwtGrantedAuthoritiesConverter(),
                                                new KeycloakRealmRoleConverter()));

                converter.setPrincipalClaimName("preferred_username");

                return converter;
        }
}
