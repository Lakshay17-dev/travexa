package com.travexa.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthUserTest {

    @Test
    void shouldExtractUserDetailsFromJwt() {
        UUID userId = UUID.randomUUID();

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(userId.toString())
                .claim("email", "user@travexa.com")
                .claim("name", "Test User")
                .claim("roles", List.of("USER", "ADMIN"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        AuthUser user = AuthUser.from(jwt);

        assertEquals(userId, user.id());
        assertEquals("user@travexa.com", user.email());
        assertEquals("Test User", user.name());
        assertTrue(user.isAdmin());
        assertEquals(2, user.roles().size());
    }

    @Test
    void shouldUseEmptyRolesWhenClaimIsMissing() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        AuthUser user = AuthUser.from(jwt);

        assertTrue(user.roles().isEmpty());
        assertFalse(user.isAdmin());
    }
}
