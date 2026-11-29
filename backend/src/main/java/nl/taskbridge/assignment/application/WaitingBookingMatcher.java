package nl.taskbridge.assignment.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import java.util.UUID;

import nl.taskbridge.booking.application.BookingAssignmentFacade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Safety net for bookings that were never matched: created while matching was switched off, or left
 * REQUESTED because matching failed right after creation. Picks them up and matches them.
 * Two runs (or instances) racing on one booking is harmless: only one can move it out of REQUESTED.
 */
@Component
public class WaitingBookingMatcher {

    private static final Logger log = LoggerFactory.getLogger(WaitingBookingMatcher.class);
    private static final int BATCH_SIZE = 20;
    /** Leaves new bookings to the matching that runs right after they are created. */
    private static final Duration GRACE_PERIOD = Duration.ofSeconds(30);

    private final BookingAssignmentFacade bookings;
    private final AssignmentEngine engine;
    private final AssignmentProperties properties;
    private final Clock clock;

    WaitingBookingMatcher(BookingAssignmentFacade bookings, AssignmentEngine engine, AssignmentProperties properties,
            Clock clock) {
        this.bookings = bookings;
        this.engine = engine;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${taskbridge.assignment.sweep-interval-ms:15000}",
            initialDelayString = "${taskbridge.assignment.sweep-interval-ms:15000}")
    void run() {
        if (!properties.enabled()) {
            return;
        }
        int matched = matchWaiting();
        if (matched > 0) {
            log.info("Matched {} bookings that were waiting in REQUESTED", matched);
        }
    }

    /** @return how many waiting bookings were matched (offered or marked unassigned) */
    public int matchWaiting() {
        Instant before = clock.instant().minus(GRACE_PERIOD);
        int matched = 0;
        for (UUID bookingId : bookings.waitingForMatching(before, BATCH_SIZE)) {
            matched += attempt(bookingId, () -> engine.match(bookingId));
        }
        for (UUID bookingId : bookings.stuckInMatching(before, BATCH_SIZE)) {
            matched += attempt(bookingId, () -> engine.continueMatching(bookingId));
        }
        return matched;
    }

    private static int attempt(UUID bookingId, Supplier<AssignmentEngine.Outcome> matching) {
        try {
            return matching.get() == AssignmentEngine.Outcome.SKIPPED ? 0 : 1;
        } catch (RuntimeException e) {
            log.error("Could not match waiting booking {}", bookingId, e);
            return 0;
        }
    }
}
