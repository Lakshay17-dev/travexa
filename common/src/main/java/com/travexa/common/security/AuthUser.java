package com.travexa.common.security;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;

public record AuthUser(
        UUID id,
        String email,
        String name,
        List<String> roles,
        String token
) {

    public static AuthUser from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");

        return new AuthUser(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString("email"),
                jwt.getClaimAsString("name"),
                roles == null ? List.of() : List.copyOf(roles),
                jwt.getTokenValue()
        );
    }

    public boolean isAdmin() {
        return roles.contains("ADMIN");
    }
}
