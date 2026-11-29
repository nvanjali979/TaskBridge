package nl.taskbridge.worker.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import nl.taskbridge.shared.security.CurrentUser;
import nl.taskbridge.worker.application.WorkerProfileService;
import nl.taskbridge.worker.domain.WorkerStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/worker/profile")
@Tag(name = "Worker profile")
class WorkerProfileController {

    private final WorkerProfileService service;

    WorkerProfileController(WorkerProfileService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('WORKER')")
    @Operation(summary = "The signed-in worker's profile")
    ResponseEntity<WorkerProfileResponse> myProfile(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.of(service.find(CurrentUser.id(jwt))
                .map(p -> new WorkerProfileResponse(p.getStatus())));
    }

    record WorkerProfileResponse(WorkerStatus status) {
    }
}
