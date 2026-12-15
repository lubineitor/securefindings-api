package com.securefindings.security;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

public class WithSystemOrganizationSecurityContextFactory
                implements WithSecurityContextFactory<WithSystemOrganization> {

        private static final UUID SYSTEM_ORGANIZATION_ID = UUID.fromString(
                        "00000000-0000-0000-0000-000000000001");

        @Override
        public SecurityContext createSecurityContext(WithSystemOrganization annotation) {
                Instant now = Instant.now();

                Jwt jwt = Jwt.withTokenValue("token-de-integracion")
                                .header("alg", "RS256")
                                .claim("sub", "system")
                                .claim("preferred_username", "system")
                                .claim("organization_id", SYSTEM_ORGANIZATION_ID.toString())
                                .issuedAt(now)
                                .expiresAt(now.plusSeconds(300))
                                .build();

                JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt);
                authentication.setAuthenticated(true);

                SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
                securityContext.setAuthentication(authentication);

                return securityContext;
        }
}