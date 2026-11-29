package nl.taskbridge.assignment.application;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import nl.taskbridge.assignment.domain.Scorer;
import nl.taskbridge.assignment.domain.Scorer.ScoredCandidate;
import nl.taskbridge.assignment.domain.ScoringWeights;
import nl.taskbridge.assignment.domain.OfferReleased;
import nl.taskbridge.assignment.infrastructure.AssignmentOfferRepository;
import nl.taskbridge.assignment.infrastructure.CandidateFinder;
import nl.taskbridge.booking.application.BookingAssignmentFacade;
import nl.taskbridge.booking.application.BookingAssignmentFacade.BookingForMatching;
import nl.taskbridge.booking.domain.BookingRequested;
import nl.taskbridge.booking.domain.IllegalBookingTransitionException;
import nl.taskbridge.catalogue.application.CatalogueService;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.Urgency;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Matches a booking to the most suitable available worker:
 * <ol>
 *   <li>find workers who pass every hard filter ({@link CandidateFinder});</li>
 *   <li>score and rank them ({@link Scorer}) with the strategy for the booking's urgency;</li>
 *   <li>offer the job to the best one, reserving their time ({@link OfferWriter});</li>
 *   <li>if that worker was booked concurrently, try the next; if nobody is left, mark the booking UNASSIGNED.</li>
 * </ol>
 */
@Service
public class AssignmentEngine {

    private static final Logger log = LoggerFactory.getLogger(AssignmentEngine.class);
    private static final int MAX_TRIES_PER_CANDIDATE = 2;

    public enum Outcome {
        OFFERED,
        UNASSIGNED,
        /** The booking was no longer waiting for matching (e.g. cancelled). */
        SKIPPED
    }

    private final BookingAssignmentFacade bookings;
    private final CatalogueService catalogue;
    private final CandidateFinder candidates;
    private final OfferWriter offers;
    private final AssignmentOfferRepository offerRepository;
    private final AssignmentProperties properties;
    private final TransactionTemplate newTransaction;

    AssignmentEngine(BookingAssignmentFacade bookings, CatalogueService catalogue, CandidateFinder candidates,
            OfferWriter offers, AssignmentOfferRepository offerRepository, AssignmentProperties properties,
            PlatformTransactionManager transactionManager) {
        this.bookings = bookings;
        this.catalogue = catalogue;
        this.candidates = candidates;
        this.offers = offers;
        this.offerRepository = offerRepository;
        this.properties = properties;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Starts matching once the booking is committed, so it is visible to every query and lock. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(BookingRequested event) {
        if (!properties.enabled()) {
            return; // automatic matching is switched off: the booking stays REQUESTED
        }
        try {
            Outcome outcome = match(event.bookingId());
            log.info("Booking {} matching finished: {}", event.bookingId(), outcome);
        } catch (RuntimeException e) {
            // The booking stays REQUESTED and can be matched again; the customer's request is not lost.
            log.error("Matching failed for booking {}", event.bookingId(), e);
        }
    }

    /** An offer was declined or expired: move on to the next candidate once that change is committed. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(OfferReleased event) {
        if (!properties.enabled()) {
            return;
        }
        try {
            Outcome outcome = continueMatching(event.bookingId());
            log.info("Booking {} re-matching finished: {}", event.bookingId(), outcome);
        } catch (RuntimeException e) {
            log.error("Re-matching failed for booking {}", event.bookingId(), e);
        }
    }

    /** Offers a booking that is back in MATCHING to the next candidate, within the attempt limit. */
    public Outcome continueMatching(UUID bookingId) {
        BookingForMatching booking = newTransaction.execute(status -> bookings.forMatching(bookingId));
        if (booking == null) {
            return Outcome.SKIPPED;
        }
        int attempts = offerRepository.countByBookingId(bookingId);
        if (attempts >= properties.maxAttempts()) {
            return markUnassigned(bookingId, "No professional accepted after " + attempts + " offers");
        }
        return offerToBestCandidate(booking);
    }

    public Outcome match(UUID bookingId) {
        BookingForMatching booking;
        try {
            booking = newTransaction.execute(status -> bookings.startMatching(bookingId));
        } catch (IllegalBookingTransitionException e) {
            log.info("Booking {} is {}; not matching", bookingId, e.getFrom());
            return Outcome.SKIPPED;
        }
        return offerToBestCandidate(booking);
    }

    /** Offers a booking in MATCHING to the best remaining candidate. */
    Outcome offerToBestCandidate(BookingForMatching booking) {
        boolean urgent = booking.urgency() == Urgency.URGENT;
        ScoringWeights weights = urgent ? properties.weights().urgent() : properties.weights().standard();
        String strategy = urgent ? "URGENT" : "BEST_MATCH";
        Instant slotEnd = booking.latestJobEnd().plus(properties.travelBuffer());

        List<ScoredCandidate> ranked = Scorer.rank(candidates.find(query(booking, slotEnd)), weights,
                latestJobEndLocal(booking));
        log.debug("Booking {}: {} eligible candidates", booking.id(), ranked.size());

        for (ScoredCandidate candidate : ranked) {
            for (int attempt = 1; attempt <= MAX_TRIES_PER_CANDIDATE; attempt++) {
                try {
                    offers.offer(booking, candidate, strategy, slotEnd);
                    return Outcome.OFFERED;
                } catch (DataIntegrityViolationException e) {
                    log.info("Worker {} was booked concurrently; trying the next candidate for booking {}",
                            candidate.candidate().workerId(), booking.id());
                    break;
                } catch (ConcurrencyFailureException e) {
                    // e.g. PostgreSQL aborted this transaction to resolve a deadlock between concurrent
                    // reservations, or the booking row changed meanwhile. Nothing was written: try again.
                    log.info("Concurrency conflict offering booking {} to worker {} (try {}): {}", booking.id(),
                            candidate.candidate().workerId(), attempt, e.getMessage());
                } catch (IllegalBookingTransitionException e) {
                    log.info("Booking {} changed to {} during matching; stopping", booking.id(), e.getFrom());
                    return Outcome.SKIPPED;
                }
            }
        }

        return markUnassigned(booking.id(), "No available professional matched the request");
    }

    private Outcome markUnassigned(UUID bookingId, String reason) {
        try {
            newTransaction.executeWithoutResult(status -> bookings.markUnassigned(bookingId, reason));
        } catch (IllegalBookingTransitionException e) {
            return Outcome.SKIPPED;
        }
        return Outcome.UNASSIGNED;
    }

    private CandidateFinder.Query query(BookingForMatching b, Instant slotEnd) {
        Instant dayStart = b.localDate().atStartOfDay(ArrivalWindow.ZONE).toInstant();
        Instant dayEnd = b.localDate().plusDays(1).atStartOfDay(ArrivalWindow.ZONE).toInstant();
        return new CandidateFinder.Query(b.id(), b.serviceCode(), catalogue.requiresCertification(b.serviceCode()),
                b.latitude(), b.longitude(), b.localDate(), b.localWindowStart(), b.localWindowEnd(),
                b.windowStart(), slotEnd, dayStart, dayEnd);
    }

    /** Local end time of the job; a job running past midnight counts as ending at the end of the day. */
    private static LocalTime latestJobEndLocal(BookingForMatching b) {
        ZonedDateTime end = b.latestJobEnd().atZone(ArrivalWindow.ZONE);
        return end.toLocalDate().isAfter(b.localDate()) ? LocalTime.MAX : end.toLocalTime();
    }
}
