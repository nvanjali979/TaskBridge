package nl.taskbridge.assignment.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import nl.taskbridge.assignment.domain.AssignmentOffer;
import nl.taskbridge.assignment.domain.OfferExceptions;
import nl.taskbridge.assignment.domain.OfferReleased;
import nl.taskbridge.assignment.domain.OfferStatus;
import nl.taskbridge.assignment.infrastructure.AssignmentOfferRepository;
import nl.taskbridge.assignment.infrastructure.ReservationStore;
import nl.taskbridge.booking.application.BookingAssignmentFacade;
import nl.taskbridge.booking.domain.BookingCancelled;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Every way an open offer can close: accepted, declined, expired or withdrawn. Each one locks the
 * offer row first, so two of them can never both succeed for the same offer, and changes the offer,
 * the worker's reservation and the booking in one transaction.
 */
@Service
public class OfferResponseService {

    private static final String HELD = "HELD";
    private static final String CONFIRMED = "CONFIRMED";
    private static final String RELEASED = "RELEASED";

    private final AssignmentOfferRepository offers;
    private final ReservationStore reservations;
    private final BookingAssignmentFacade bookings;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    OfferResponseService(AssignmentOfferRepository offers, ReservationStore reservations,
            BookingAssignmentFacade bookings, ApplicationEventPublisher events, Clock clock) {
        this.offers = offers;
        this.reservations = reservations;
        this.bookings = bookings;
        this.events = events;
        this.clock = clock;
    }

    /**
     * The worker accepts: the offer is accepted, their time confirmed and the booking CONFIRMED with them.
     *
     * @throws OfferExceptions.OfferNotOpen if the offer was already answered, expired or withdrawn
     * @throws OfferExceptions.OfferExpired if the response time has passed
     */
    @Transactional
    public void accept(UUID offerId, UUID workerId) {
        AssignmentOffer offer = lockOwnOffer(offerId, workerId);
        Instant now = clock.instant();
        if (offer.isOpen() && offer.isPastExpiry(now)) {
            throw new OfferExceptions.OfferExpired();
        }
        offer.accept(now);
        reservations.changeStatus(offer.getBookingId(), workerId, HELD, CONFIRMED, now);
        bookings.confirm(offer.getBookingId(), workerId);
    }

    /** The worker declines: their time is released and the job goes to the next professional. */
    @Transactional
    public void decline(UUID offerId, UUID workerId) {
        AssignmentOffer offer = lockOwnOffer(offerId, workerId);
        Instant now = clock.instant();
        offer.decline(now);
        release(offer, "Declined by the professional", now);
    }

    /**
     * Expires the offer if it is still open and its time is up. Skips offers locked by another
     * transaction (e.g. a worker accepting at this very moment); they are picked up next round if needed.
     *
     * @return whether the offer was expired
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expireIfDue(UUID offerId) {
        Instant now = clock.instant();
        return offers.lockOpenSkipLocked(offerId)
                .filter(offer -> offer.isPastExpiry(now))
                .map(offer -> {
                    offer.expire(now);
                    release(offer, "Offer expired without a response", now);
                    return true;
                })
                .orElse(false);
    }

    /** Runs inside the customer's cancellation transaction. */
    @EventListener
    @Transactional
    public void on(BookingCancelled event) {
        Instant now = clock.instant();
        offers.findByBookingIdAndStatusForUpdate(event.bookingId(), OfferStatus.OFFERED)
                .ifPresent(offer -> offer.withdraw(now));
        reservations.releaseAll(event.bookingId(), now);
    }

    private AssignmentOffer lockOwnOffer(UUID offerId, UUID workerId) {
        return offers.findByIdForUpdate(offerId)
                .filter(offer -> offer.getWorkerId().equals(workerId))
                .orElseThrow(OfferExceptions.OfferNotFound::new);
    }

    private void release(AssignmentOffer offer, String reason, Instant now) {
        offers.saveAndFlush(offer);
        reservations.changeStatus(offer.getBookingId(), offer.getWorkerId(), HELD, RELEASED, now);
        bookings.returnToMatching(offer.getBookingId(), reason);
        events.publishEvent(new OfferReleased(offer.getBookingId()));
    }
}
