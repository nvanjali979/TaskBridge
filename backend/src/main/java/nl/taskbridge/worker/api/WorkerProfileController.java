package nl.taskbridge.worker.api;

import java.time.LocalTime;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import nl.taskbridge.shared.security.CurrentUser;
import nl.taskbridge.worker.application.WorkerProfileService;
import nl.taskbridge.worker.application.WorkerProfileService.HoursInput;
import nl.taskbridge.worker.application.WorkerProfileService.SkillInput;
import nl.taskbridge.worker.application.WorkerProfileService.UpdateProfileCommand;
import nl.taskbridge.worker.application.WorkerProfileView;
import nl.taskbridge.worker.domain.ExperienceLevel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/worker/profile")
@PreAuthorize("hasRole('WORKER')")
@Tag(name = "Worker profile")
class WorkerProfileController {

    private final WorkerProfileService service;

    WorkerProfileController(WorkerProfileService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "The signed-in worker's profile")
    ResponseEntity<WorkerProfileView> myProfile(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.of(service.view(CurrentUser.id(jwt)));
    }

    @PutMapping
    @Operation(summary = "Save skills, base location, limits and working hours")
    WorkerProfileView update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return service.update(CurrentUser.id(jwt), request.toCommand());
    }

    record UpdateProfileRequest(
            @NotNull @Valid AddressInput baseAddress,
            @NotNull @Min(1) @Max(100) Integer maxTravelKm,
            @NotNull @Min(1) @Max(10) Integer maxDailyJobs,
            @NotEmpty(message = "choose at least one service") @Size(max = 20) List<@Valid SkillRequest> skills,
            @NotEmpty(message = "choose at least one working day") @Size(max = 7) List<@Valid HoursRequest> workingHours) {

        UpdateProfileCommand toCommand() {
            return new UpdateProfileCommand(baseAddress.postcode(), baseAddress.houseNumber(), baseAddress.addition(),
                    maxTravelKm, maxDailyJobs,
                    skills.stream().map(s -> new SkillInput(s.serviceCode(), s.experienceLevel(), s.certificationRef()))
                            .toList(),
                    workingHours.stream().map(h -> new HoursInput(h.dayOfWeek(), h.start(), h.end())).toList());
        }
    }

    record AddressInput(@NotBlank String postcode, @NotNull @Min(1) @Max(99999) Integer houseNumber,
            @Size(max = 10) String addition) {
    }

    record SkillRequest(@NotBlank String serviceCode, @NotNull ExperienceLevel experienceLevel,
            @Size(max = 60) String certificationRef) {
    }

    record HoursRequest(@NotNull @Min(1) @Max(7) Integer dayOfWeek, @NotNull LocalTime start, @NotNull LocalTime end) {
    }
}
