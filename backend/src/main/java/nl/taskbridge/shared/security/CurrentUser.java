package nl.taskbridge.shared.security;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

/** Helpers for reading the authenticated user from a validated JWT. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
