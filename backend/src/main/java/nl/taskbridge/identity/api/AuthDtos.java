package nl.taskbridge.identity.api;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import nl.taskbridge.identity.domain.Role;
import nl.taskbridge.identity.domain.User;

/** Request and response bodies for the authentication API. */
public final class AuthDtos {

    /** Phone numbers: optional leading +, then digits, spaces, dashes or brackets. */
    static final String PHONE_PATTERN = "^\\+?[0-9 ()-]{8,20}$";

    private AuthDtos() {
    }

    public record RegisterCustomerRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72, message = "must be between 8 and 72 characters") String password,
            @NotBlank @Size(max = 100) String fullName,
            @Pattern(regexp = PHONE_PATTERN, message = "must be a valid phone number") String phone) {
    }

    public record RegisterWorkerRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72, message = "must be between 8 and 72 characters") String password,
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Pattern(regexp = PHONE_PATTERN, message = "must be a valid phone number") String phone) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {
    }

    public record UserResponse(UUID id, String email, String fullName, String phone, Role role) {
        static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(), user.getRole());
        }
    }

    public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, UserResponse user) {
    }
}
