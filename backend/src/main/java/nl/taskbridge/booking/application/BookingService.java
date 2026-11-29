package nl.taskbridge.booking.application;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import nl.taskbridge.booking.application.BookingViews.BookingView;
import nl.taskbridge.booking.domain.Booking;
import nl.taskbridge.booking.domain.PriceSnapshot;
import nl.taskbridge.booking.domain.ServiceAddress;
import nl.taskbridge.booking.infrastructure.BookingRepository;
import nl.taskbridge.catalogue.application.CatalogueService;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.PriceCalculator;
import nl.taskbridge.catalogue.domain.PriceEstimate;
import nl.taskbridge.catalogue.domain.ServiceCategory;
import nl.taskbridge.catalogue.domain.Urgency;
import nl.taskbridge.shared.error.InvalidRequestException;
import nl.taskbridge.shared.geo.AddressLookupService;
import nl.taskbridge.shared.geo.GeocodedAddress;
import nl.taskbridge.booking.domain.BookingRequested;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
public class BookingService {

    /** How far ahead an arrival window must start. Urgent jobs can be booked for later today. */
    static final Duration STANDARD_LEAD_TIME = Duration.ofHours(12);
    static final Duration URGENT_LEAD_TIME = Duration.ofHours(1);
    static final int MAX_DAYS_AHEAD = 60;

    private final BookingRepository bookings;
    private final CatalogueService catalogue;
    private final AddressLookupService addresses;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    BookingService(BookingRepository bookings, CatalogueService catalogue, AddressLookupService addresses,
            ApplicationEventPublisher events, Clock clock) {
        this.bookings = bookings;
        this.catalogue = catalogue;
        this.addresses = addresses;
        this.events = events;
        this.clock = clock;
    }

    public record CreateBookingCommand(
            UUID customerId,
            String idempotencyKey,
            String serviceCode,
            String description,
            Urgency urgency,
            LocalDate date,
            LocalTime windowStart,
            String postcode,
            int houseNumber,
            String addition) {
    }

    /**
     * Creates a booking. The address is verified and the price calculated on the server; client-side
     * values are never trusted. Callers handle idempotent replays (see {@link #findByIdempotencyKey}).
     */
    @Transactional
    public BookingView create(CreateBookingCommand command) {
        ServiceCategory service = catalogue.activeService(command.serviceCode());
        ArrivalWindow window = validateWindow(command.date(), command.windowStart(), command.urgency());
        GeocodedAddress address = addresses.verify(command.postcode(), command.houseNumber(), command.addition());
        PriceEstimate estimate = PriceCalculator.estimate(service, command.urgency(), window);

        Booking booking = Booking.request(
                nextReference(),
                command.customerId(),
                service.getCode(),
                command.description(),
                command.urgency(),
                window,
                estimate.durationMinutes(),
                ServiceAddress.of(address),
                PriceSnapshot.of(estimate),
                command.idempotencyKey(),
                clock.instant());
        bookings.saveAndFlush(booking);
        // Matching starts after this transaction commits (see the assignment module).
        events.publishEvent(new BookingRequested(booking.getId()));
        return BookingViews.of(booking, service.getName(), true);
    }

    @Transactional(readOnly = true)
    public Optional<BookingView> findByIdempotencyKey(UUID customerId, String idempotencyKey) {
        return bookings.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey)
                .map(b -> BookingViews.of(b, serviceName(b.getServiceCode()), true));
    }

    @Transactional(readOnly = true)
    public List<BookingView> listForCustomer(UUID customerId) {
        Map<String, String> names = catalogue.serviceNames();
        return bookings.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(b -> BookingViews.of(b, names.getOrDefault(b.getServiceCode(), b.getServiceCode()), false))
                .toList();
    }

    @Transactional(readOnly = true)
    public BookingView getForCustomer(UUID bookingId, UUID customerId) {
        Booking booking = ownedBooking(bookingId, customerId);
        return BookingViews.of(booking, serviceName(booking.getServiceCode()), true);
    }

    @Transactional
    public BookingView cancelByCustomer(UUID bookingId, UUID customerId, String reason) {
        Booking booking = ownedBooking(bookingId, customerId);
        booking.cancelByCustomer(customerId, reason == null || reason.isBlank() ? null : reason.trim(),
                clock.instant());
        bookings.saveAndFlush(booking);
        return BookingViews.of(booking, serviceName(booking.getServiceCode()), true);
    }

    private ArrivalWindow validateWindow(LocalDate date, LocalTime start, Urgency urgency) {
        if (!ArrivalWindow.isSupportedStart(start)) {
            throw new InvalidRequestException("windowStart", "must be one of the available arrival windows");
        }
        ArrivalWindow window = new ArrivalWindow(date, start);
        Instant now = clock.instant();
        Duration leadTime = urgency == Urgency.URGENT ? URGENT_LEAD_TIME : STANDARD_LEAD_TIME;
        if (window.startInstant().isBefore(now.plus(leadTime))) {
            throw new InvalidRequestException("windowStart", urgency == Urgency.URGENT
                    ? "Urgent jobs need an arrival window starting at least 1 hour from now."
                    : "Choose an arrival window at least 12 hours from now, or mark the job as urgent.");
        }
        LocalDate today = LocalDate.now(clock.withZone(ArrivalWindow.ZONE));
        if (date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw new InvalidRequestException("date", "can be at most " + MAX_DAYS_AHEAD + " days ahead");
        }
        return window;
    }

    private Booking ownedBooking(UUID bookingId, UUID customerId) {
        // Someone else's booking is reported as not found, so ids cannot be probed.
        return bookings.findByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(BookingNotFound::new);
    }

    private String serviceName(String code) {
        return catalogue.serviceNames().getOrDefault(code, code);
    }

    private String nextReference() {
        return "TB-" + bookings.nextReferenceNumber();
    }

    public static class BookingNotFound extends ErrorResponseException {
        public BookingNotFound() {
            super(HttpStatus.NOT_FOUND, problem(), null);
        }

        private static ProblemDetail problem() {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Booking not found.");
            problem.setTitle("Booking not found");
            problem.setType(URI.create("urn:taskbridge:problem:booking-not-found"));
            return problem;
        }
    }
}
