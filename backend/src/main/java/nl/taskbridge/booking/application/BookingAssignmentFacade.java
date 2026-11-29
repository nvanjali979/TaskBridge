package nl.taskbridge.booking.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import nl.taskbridge.booking.domain.Booking;
import nl.taskbridge.booking.domain.BookingStatus;
import nl.taskbridge.booking.infrastructure.BookingRepository;
import nl.taskbridge.catalogue.application.CatalogueService;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.Urgency;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The booking module's API for the assignment module: read what matching needs and move a booking
 * through the matching states. Methods join the caller's transaction.
 */
@Service
public class BookingAssignmentFacade {

    private final BookingRepository bookings;
    private final CatalogueService catalogue;
    private final Clock clock;

    BookingAssignmentFacade(BookingRepository bookings, CatalogueService catalogue, Clock clock) {
        this.bookings = bookings;
        this.catalogue = catalogue;
        this.clock = clock;
    }

    /** Everything the matching engine needs about a booking. Local date/times are Dutch time. */
    public record BookingForMatching(
            UUID id,
            String serviceCode,
            Urgency urgency,
            Instant windowStart,
            Instant windowEnd,
            int durationMinutes,
            double latitude,
            double longitude,
            LocalDate localDate,
            LocalTime localWindowStart,
            LocalTime localWindowEnd) {

        /** When the job is expected to end at the latest: the end of the arrival window plus the job duration. */
        public Instant latestJobEnd() {
            return windowEnd.plusSeconds(durationMinutes * 60L);
        }
    }

    /** What a worker sees about a job before accepting it. Excludes the exact address. */
    public record JobSummary(
            UUID bookingId,
            String reference,
            String serviceCode,
            String serviceName,
            String description,
            Urgency urgency,
            BookingStatus status,
            LocalDate date,
            LocalTime windowStart,
            LocalTime windowEnd,
            int estimatedDurationMinutes,
            String area,
            BigDecimal jobValueNet) {
    }

    /** Moves the booking from REQUESTED to MATCHING and returns its matching data. */
    @Transactional
    public BookingForMatching startMatching(UUID bookingId) {
        Booking booking = load(bookingId);
        booking.transitionTo(BookingStatus.MATCHING, null, null, clock.instant());
        return toMatching(booking);
    }

    @Transactional
    public void markOffered(UUID bookingId) {
        load(bookingId).transitionTo(BookingStatus.OFFERED, null, null, clock.instant());
    }

    @Transactional
    public void markUnassigned(UUID bookingId, String reason) {
        load(bookingId).transitionTo(BookingStatus.UNASSIGNED, null, reason, clock.instant());
    }

    @Transactional(readOnly = true)
    public Map<UUID, JobSummary> jobSummaries(Collection<UUID> bookingIds) {
        Map<String, String> names = catalogue.serviceNames();
        return bookings.findAllById(bookingIds).stream()
                .map(b -> toSummary(b, names))
                .collect(Collectors.toMap(JobSummary::bookingId, Function.identity()));
    }

    private Booking load(UUID bookingId) {
        return bookings.findById(bookingId).orElseThrow(BookingService.BookingNotFound::new);
    }

    private static BookingForMatching toMatching(Booking b) {
        ZonedDateTime start = b.getArrivalWindowStart().atZone(ArrivalWindow.ZONE);
        ZonedDateTime end = b.getArrivalWindowEnd().atZone(ArrivalWindow.ZONE);
        return new BookingForMatching(b.getId(), b.getServiceCode(), b.getUrgency(), b.getArrivalWindowStart(),
                b.getArrivalWindowEnd(), b.getEstimatedDurationMinutes(), b.getAddress().getLatitude(),
                b.getAddress().getLongitude(), start.toLocalDate(), start.toLocalTime(), end.toLocalTime());
    }

    private static JobSummary toSummary(Booking b, Map<String, String> names) {
        ZonedDateTime start = b.getArrivalWindowStart().atZone(ArrivalWindow.ZONE);
        ZonedDateTime end = b.getArrivalWindowEnd().atZone(ArrivalWindow.ZONE);
        // Only the postcode digits and city until the worker has accepted: the customer's privacy comes first.
        String area = b.getAddress().getPostcode().substring(0, 4) + " " + b.getAddress().getCity();
        return new JobSummary(b.getId(), b.getReference(), b.getServiceCode(),
                names.getOrDefault(b.getServiceCode(), b.getServiceCode()), b.getDescription(), b.getUrgency(),
                b.getStatus(), start.toLocalDate(), start.toLocalTime(), end.toLocalTime(),
                b.getEstimatedDurationMinutes(), area, b.getPrice().getNet());
    }
}
