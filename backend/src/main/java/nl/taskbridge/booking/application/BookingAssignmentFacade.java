package nl.taskbridge.booking.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import nl.taskbridge.booking.domain.Booking;
import nl.taskbridge.booking.domain.BookingStatus;
import nl.taskbridge.booking.domain.ServiceAddress;
import nl.taskbridge.booking.infrastructure.BookingRepository;
import nl.taskbridge.catalogue.application.CatalogueService;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.Urgency;
import nl.taskbridge.identity.application.UserDirectory;
import nl.taskbridge.identity.application.UserDirectory.Contact;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The booking module's API for the assignment module: read what matching needs and move a booking
 * through the matching states. Methods join the caller's transaction.
 */
@Service
public class BookingAssignmentFacade {

    /** Statuses in which the assigned worker sees the full address and the customer's contact details. */
    private static final Set<BookingStatus> ASSIGNED_STATUSES =
            Set.of(BookingStatus.CONFIRMED, BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED);

    private final BookingRepository bookings;
    private final CatalogueService catalogue;
    private final UserDirectory users;
    private final Clock clock;

    BookingAssignmentFacade(BookingRepository bookings, CatalogueService catalogue, UserDirectory users, Clock clock) {
        this.bookings = bookings;
        this.catalogue = catalogue;
        this.users = users;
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

    /**
     * What a worker sees about a job. Before they are assigned, only the area (postcode digits and city);
     * once assigned, also the full address and the customer's contact details.
     */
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
            BigDecimal jobValueNet,
            String address,
            String customerName,
            String customerPhone) {
    }

    /** Moves the booking from REQUESTED to MATCHING and returns its matching data. */
    @Transactional
    public BookingForMatching startMatching(UUID bookingId) {
        Booking booking = load(bookingId);
        booking.transitionTo(BookingStatus.MATCHING, null, null, clock.instant());
        return toMatching(booking);
    }

    /** Matching data for a booking that is already MATCHING (e.g. after a decline), or null otherwise. */
    @Transactional(readOnly = true)
    public BookingForMatching forMatching(UUID bookingId) {
        Booking booking = load(bookingId);
        return booking.getStatus() == BookingStatus.MATCHING ? toMatching(booking) : null;
    }

    /**
     * Bookings still REQUESTED (never matched, e.g. created while matching was switched off or after a
     * failed attempt) whose arrival window is still in the future. Only bookings older than
     * {@code createdBefore}, so a booking being matched right after creation is left alone.
     */
    @Transactional(readOnly = true)
    public List<UUID> waitingForMatching(Instant createdBefore, int limit) {
        return bookings.findWaitingForMatching(createdBefore, clock.instant(), limit);
    }

    /** Bookings left in MATCHING since {@code updatedBefore} (an interrupted matching attempt). */
    @Transactional(readOnly = true)
    public List<UUID> stuckInMatching(Instant updatedBefore, int limit) {
        return bookings.findStuckInMatching(updatedBefore, clock.instant(), limit);
    }

    @Transactional
    public void markOffered(UUID bookingId) {
        load(bookingId).transitionTo(BookingStatus.OFFERED, null, null, clock.instant());
    }

    @Transactional
    public void markUnassigned(UUID bookingId, String reason) {
        load(bookingId).transitionTo(BookingStatus.UNASSIGNED, null, reason, clock.instant());
    }

    /** The worker accepted the offer. */
    @Transactional
    public void confirm(UUID bookingId, UUID workerId) {
        load(bookingId).confirmWith(workerId, clock.instant());
    }

    /** The offer was declined or expired: look for another professional. */
    @Transactional
    public void returnToMatching(UUID bookingId, String reason) {
        load(bookingId).transitionTo(BookingStatus.MATCHING, null, reason, clock.instant());
    }

    @Transactional(readOnly = true)
    public Map<UUID, JobSummary> jobSummaries(Collection<UUID> bookingIds, UUID viewerWorkerId) {
        List<Booking> found = bookings.findAllById(bookingIds);
        Map<String, String> names = catalogue.serviceNames();
        Map<UUID, Contact> customers = users.contacts(found.stream()
                .filter(b -> isVisibleToAssignedWorker(b, viewerWorkerId))
                .map(Booking::getCustomerId)
                .collect(Collectors.toSet()));
        return found.stream()
                .map(b -> toSummary(b, names, isVisibleToAssignedWorker(b, viewerWorkerId)
                        ? customers.get(b.getCustomerId()) : null))
                .collect(Collectors.toMap(JobSummary::bookingId, Function.identity()));
    }

    private Booking load(UUID bookingId) {
        return bookings.findById(bookingId).orElseThrow(BookingService.BookingNotFound::new);
    }

    private static boolean isVisibleToAssignedWorker(Booking b, UUID workerId) {
        return b.isAssignedTo(workerId) && ASSIGNED_STATUSES.contains(b.getStatus());
    }

    private static BookingForMatching toMatching(Booking b) {
        ZonedDateTime start = b.getArrivalWindowStart().atZone(ArrivalWindow.ZONE);
        ZonedDateTime end = b.getArrivalWindowEnd().atZone(ArrivalWindow.ZONE);
        return new BookingForMatching(b.getId(), b.getServiceCode(), b.getUrgency(), b.getArrivalWindowStart(),
                b.getArrivalWindowEnd(), b.getEstimatedDurationMinutes(), b.getAddress().getLatitude(),
                b.getAddress().getLongitude(), start.toLocalDate(), start.toLocalTime(), end.toLocalTime());
    }

    /** @param customer the customer's contact details, only when the viewer is the assigned worker */
    private static JobSummary toSummary(Booking b, Map<String, String> names, Contact customer) {
        ZonedDateTime start = b.getArrivalWindowStart().atZone(ArrivalWindow.ZONE);
        ZonedDateTime end = b.getArrivalWindowEnd().atZone(ArrivalWindow.ZONE);
        ServiceAddress a = b.getAddress();
        String area = a.getPostcode().substring(0, 4) + " " + a.getCity();
        String fullAddress = customer == null ? null
                : a.getStreet() + " " + a.getHouseNumber() + (a.getAddition() == null ? "" : "-" + a.getAddition())
                        + ", " + a.getPostcode().substring(0, 4) + " " + a.getPostcode().substring(4) + " "
                        + a.getCity();
        return new JobSummary(b.getId(), b.getReference(), b.getServiceCode(),
                names.getOrDefault(b.getServiceCode(), b.getServiceCode()), b.getDescription(), b.getUrgency(),
                b.getStatus(), start.toLocalDate(), start.toLocalTime(), end.toLocalTime(),
                b.getEstimatedDurationMinutes(), area, b.getPrice().getNet(), fullAddress,
                customer == null ? null : customer.fullName(), customer == null ? null : customer.phone());
    }
}
