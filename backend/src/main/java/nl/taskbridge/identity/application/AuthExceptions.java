package nl.taskbridge.identity.application;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Authentication and registration errors, rendered as problem details. */
public final class AuthExceptions {

    private AuthExceptions() {
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, String type) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("urn:taskbridge:problem:" + type));
        return problem;
    }

    public static class EmailAlreadyRegistered extends ErrorResponseException {
        public EmailAlreadyRegistered() {
            super(HttpStatus.CONFLICT,
                    problem(HttpStatus.CONFLICT, "Email already registered",
                            "An account with this email address already exists.", "email-already-registered"),
                    null);
        }
    }

    public static class InvalidCredentials extends ErrorResponseException {
        public InvalidCredentials() {
            super(HttpStatus.UNAUTHORIZED,
                    problem(HttpStatus.UNAUTHORIZED, "Invalid credentials",
                            "Invalid email or password.", "invalid-credentials"),
                    null);
        }
    }

    public static class AccountSuspended extends ErrorResponseException {
        public AccountSuspended() {
            super(HttpStatus.FORBIDDEN,
                    problem(HttpStatus.FORBIDDEN, "Account suspended",
                            "This account has been suspended. Please contact support.", "account-suspended"),
                    null);
        }
    }

    public static class UserNotFound extends ErrorResponseException {
        public UserNotFound() {
            super(HttpStatus.NOT_FOUND,
                    problem(HttpStatus.NOT_FOUND, "User not found", "The user no longer exists.", "user-not-found"),
                    null);
        }
    }
}
