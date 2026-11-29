package nl.taskbridge.assignment.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import nl.taskbridge.assignment.domain.AssignmentOffer;
import nl.taskbridge.assignment.domain.Scorer.ScoredCandidate;
import nl.taskbridge.assignment.infrastructure.AssignmentOfferRepository;
import nl.taskbridge.assignment.infrastructure.ReservationStore;
import nl.taskbridge.booking.application.BookingAssignmentFacade;
import nl.taskbridge.booking.application.BookingAssignmentFacade.BookingForMatching;
import nl.taskbridge.catalogue.domain.Urgency;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Offers a booking to one worker atomically: hold the worker's time, record the offer and move the
 * booking to OFFERED, or none of it. Each attempt runs in its own transaction so a failed attempt
 * (e.g. the worker was booked a moment ago) leaves nothing behind and the engine can try the next one.
 */
@Component
class OfferWriter {

    private final ReservationStore reservations;
    private final AssignmentOfferRepository offers;
    private final BookingAssignmentFacade bookings;
    private final AssignmentProperties properties;
    private final Clock clock;

    OfferWriter(ReservationStore reservations, AssignmentOfferRepository offers, BookingAssignmentFacade bookings,
            AssignmentProperties properties, Clock clock) {
        this.reservations = reservations;
        this.offers = offers;
        this.bookings = bookings;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * @throws org.springframework.dao.DataIntegrityViolationException if the worker's time is already taken
     * @throws nl.taskbridge.booking.domain.IllegalBookingTransitionException if the booking changed meanwhile
     *         (e.g. the customer cancelled)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AssignmentOffer offer(BookingForMatching booking, ScoredCandidate chosen, String strategy, Instant slotEnd) {
        Instant now = clock.instant();
        reservations.hold(chosen.candidate().workerId(), booking.id(), booking.windowStart(), slotEnd, now);

        Duration timeout = booking.urgency() == Urgency.URGENT
                ? properties.urgentOfferTimeout()
                : properties.offerTimeout();
        int attemptNo = offers.countByBookingId(booking.id()) + 1;
        AssignmentOffer offer = offers.saveAndFlush(AssignmentOffer.create(booking.id(), chosen.candidate().workerId(),
                attemptNo, strategy, chosen.score(), chosen.candidate().distanceKm(), now, now.plus(timeout)));

        bookings.markOffered(booking.id());
        return offer;
    }
}
