package nl.taskbridge.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import nl.taskbridge.identity.api.AuthDtos.AuthResponse;
import nl.taskbridge.identity.api.AuthDtos.LoginRequest;
import nl.taskbridge.identity.api.AuthDtos.RegisterCustomerRequest;
import nl.taskbridge.identity.api.AuthDtos.RegisterWorkerRequest;
import nl.taskbridge.identity.api.AuthDtos.UserResponse;
import nl.taskbridge.identity.application.AuthService;
import nl.taskbridge.identity.application.TokenService;
import nl.taskbridge.identity.domain.User;
import nl.taskbridge.shared.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;

    AuthController(AuthService authService, TokenService tokenService) {
        this.authService = authService;
        this.tokenService = tokenService;
    }

    @PostMapping("/register/customer")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Register a customer account and sign in")
    AuthResponse registerCustomer(@Valid @RequestBody RegisterCustomerRequest request) {
        User user = authService.registerCustomer(request.email(), request.password(), request.fullName(), request.phone());
        return toAuthResponse(user);
    }

    @PostMapping("/register/worker")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Register a worker account (pending verification) and sign in")
    AuthResponse registerWorker(@Valid @RequestBody RegisterWorkerRequest request) {
        User user = authService.registerWorker(request.email(), request.password(), request.fullName(), request.phone());
        return toAuthResponse(user);
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Sign in with email and password")
    AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return toAuthResponse(authService.authenticate(request.email(), request.password()));
    }

    @GetMapping("/me")
    @Operation(summary = "The signed-in user")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(authService.getUser(CurrentUser.id(jwt)));
    }

    private AuthResponse toAuthResponse(User user) {
        TokenService.IssuedToken token = tokenService.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresAt(), UserResponse.from(user));
    }
}
