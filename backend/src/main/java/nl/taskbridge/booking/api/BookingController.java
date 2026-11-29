package nl.taskbridge.booking.api;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import nl.taskbridge.booking.application.BookingService;
import nl.taskbridge.booking.application.BookingService.CreateBookingCommand;
import nl.taskbridge.booking.application.BookingViews.BookingView;
import nl.taskbridge.catalogue.domain.Urgency;
import nl.taskbridge.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Bookings")
class BookingController {

    static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    private final BookingService bookings;

    BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    /**
     * Creates a booking. Retrying with the same {@code Idempotency-Key} returns the original booking
     * (200) instead of creating a duplicate (201), so double submits and network retries are safe.
     */
    @PostMapping
    @Operation(summary = "Request a service")
    ResponseEntity<BookingView> create(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Unique per booking attempt, e.g. a UUID generated when the form opens")
            @RequestHeader(IDEMPOTENCY_HEADER) @Size(min = 8, max = 64)
            @Pattern(regexp = "^[A-Za-z0-9-]+$") String idempotencyKey,
            @Valid @RequestBody CreateBookingRequest request) {
        UUID customerId = CurrentUser.id(jwt);

        var replay = bookings.findByIdempotencyKey(customerId, idempotencyKey);
        if (replay.isPresent()) {
            return ResponseEntity.ok(replay.get());
        }
        try {
            BookingView created = bookings.create(request.toCommand(customerId, idempotencyKey));
            return ResponseEntity.created(URI.create("/api/bookings/" + created.id())).body(created);
        } catch (DataIntegrityViolationException e) {
            // A concurrent request with the same key won the race: return its booking.
            return bookings.findByIdempotencyKey(customerId, idempotencyKey)
                    .map(ResponseEntity::ok)
                    .orElseThrow(() -> e);
        }
    }

    @GetMapping
    @Operation(summary = "My bookings, newest first")
    List<BookingView> list(@AuthenticationPrincipal Jwt jwt) {
        return bookings.listForCustomer(CurrentUser.id(jwt));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One of my bookings, with its status history")
    BookingView get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return bookings.getForCustomer(id, CurrentUser.id(jwt));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel one of my bookings before work starts")
    BookingView cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody(required = false) CancelRequest request) {
        return bookings.cancelByCustomer(id, CurrentUser.id(jwt), request == null ? null : request.reason());
    }

    record CreateBookingRequest(
            @NotBlank String serviceCode,
            @NotBlank @Size(min = 10, max = 2000, message = "must be between 10 and 2000 characters")
            String description,
            @NotNull Urgency urgency,
            @NotNull LocalDate date,
            @NotNull LocalTime windowStart,
            @NotNull @Valid AddressInput address) {

        CreateBookingCommand toCommand(UUID customerId, String idempotencyKey) {
            return new CreateBookingCommand(customerId, idempotencyKey, serviceCode, description, urgency, date,
                    windowStart, address.postcode(), address.houseNumber(), address.addition());
        }
    }

    record AddressInput(
            @NotBlank String postcode,
            @NotNull @Min(1) @Max(99999) Integer houseNumber,
            @Size(max = 10) String addition) {
    }

    record CancelRequest(@Size(max = 500) String reason) {
    }
}
