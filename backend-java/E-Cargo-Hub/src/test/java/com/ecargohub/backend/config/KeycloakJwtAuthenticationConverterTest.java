package com.ecargohub.backend.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakJwtAuthenticationConverterTest {

    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    @Test
    void mapsRealmRolesToSpringAuthorities() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("preferred_username", "fleet-admin")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "VIEWER")))
                .build();

        var authentication = converter.convert(jwt);

        assertTrue(authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
        assertTrue(authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_VIEWER")));
    }

    @Test
    void ignoresNonCollectionRolesAndFallsBackToSubject() {
        Jwt noRealmAccess = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-0")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        assertTrue(converter.convert(noRealmAccess).getName().equals("user-0"));

        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("realm_access", Map.of("roles", "ADMIN"))
                .build();

        var authentication = converter.convert(jwt);

        assertTrue(authentication.getName().equals("user-1"));

        Jwt mixedRoles = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-2")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of("ADMIN", 42)))
                .build();
        var mixedAuthentication = converter.convert(mixedRoles);
        assertTrue(mixedAuthentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }
}
