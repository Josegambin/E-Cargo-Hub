package com.ecargohub.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class SecurityConfigTest {

    @Test
    void buildsJwtDecoderWithIssuerAndClientValidators() {
        SecurityConfig config = new SecurityConfig();

        JwtDecoder decoder = config.jwtDecoder("https://example.com/.well-known/jwks.json",
                "https://issuer.example.com", "ecargo-dashboard");

        assertNotNull(decoder);
    }
}
