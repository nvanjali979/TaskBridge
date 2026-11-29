package nl.taskbridge.booking.api;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import nl.taskbridge.booking.application.BookingService;
import nl.taskbridge.shared.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Actions the assigned professional takes on the day of the job. */
@RestController
@RequestMapping("/api/worker/jobs/{bookingId}")
@PreAuthorize("hasRole('WORKER')")
@Tag(name = "Worker jobs")
class WorkerJobController {

    private final BookingService bookings;

    WorkerJobController(BookingService bookings) {
        this.bookings = bookings;
    }

    @PostMapping("/start")
    @Operation(summary = "Start work on a confirmed job")
    ResponseEntity<Void> start(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bookingId) {
        bookings.startWork(bookingId, CurrentUser.id(jwt));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/complete")
    @Operation(summary = "Mark a job in progress as completed")
    ResponseEntity<Void> complete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bookingId) {
        bookings.completeWork(bookingId, CurrentUser.id(jwt));
        return ResponseEntity.noContent().build();
    }
}
