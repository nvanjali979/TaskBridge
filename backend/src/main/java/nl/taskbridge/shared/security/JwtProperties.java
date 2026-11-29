package nl.taskbridge.shared.security;

import java.time.Duration;
import java.util.Base64;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("taskbridge.security.jwt")
public record JwtProperties(String secret, String issuer, Duration ttl) {

    private static final int MIN_KEY_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("taskbridge.security.jwt.secret (JWT_SECRET) must be set");
        }
        if (Base64.getDecoder().decode(secret).length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT secret must be a Base64-encoded key of at least 32 bytes");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "taskbridge";
        }
        if (ttl == null) {
            ttl = Duration.ofHours(24);
        }
    }

    public byte[] secretBytes() {
        return Base64.getDecoder().decode(secret);
    }
}
