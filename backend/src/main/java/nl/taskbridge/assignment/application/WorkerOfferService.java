package nl.taskbridge.assignment.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import nl.taskbridge.assignment.domain.AssignmentOffer;
import nl.taskbridge.assignment.domain.OfferExceptions;
import nl.taskbridge.assignment.domain.OfferStatus;
import nl.taskbridge.assignment.domain.ScoreBreakdown;
import nl.taskbridge.assignment.infrastructure.AssignmentOfferRepository;
import nl.taskbridge.booking.application.BookingAssignmentFacade;
import nl.taskbridge.booking.application.BookingAssignmentFacade.JobSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkerOfferService {

    private static final int MAX_OFFERS = 50;

    private final AssignmentOfferRepository offers;
    private final BookingAssignmentFacade bookings;

    WorkerOfferService(AssignmentOfferRepository offers, BookingAssignmentFacade bookings) {
        this.offers = offers;
        this.bookings = bookings;
    }

    public record WorkerOfferView(
            UUID id,
            OfferStatus status,
            Instant offeredAt,
            Instant expiresAt,
            BigDecimal distanceKm,
            ScoreBreakdown score,
            JobSummary job) {
    }

    /** The worker's offers, newest first. */
    @Transactional(readOnly = true)
    public List<WorkerOfferView> forWorker(UUID workerId) {
        List<AssignmentOffer> mine = offers.findByWorkerIdOrderByOfferedAtDesc(workerId).stream()
                .limit(MAX_OFFERS)
                .toList();
        return views(mine, workerId);
    }

    /** One of the worker's offers; another worker's offer is reported as not found. */
    @Transactional(readOnly = true)
    public WorkerOfferView one(UUID offerId, UUID workerId) {
        AssignmentOffer offer = offers.findById(offerId)
                .filter(o -> o.getWorkerId().equals(workerId))
                .orElseThrow(OfferExceptions.OfferNotFound::new);
        return views(List.of(offer), workerId).getFirst();
    }

    private List<WorkerOfferView> views(List<AssignmentOffer> list, UUID workerId) {
        Map<UUID, JobSummary> jobs = bookings.jobSummaries(
                list.stream().map(AssignmentOffer::getBookingId).toList(), workerId);
        return list.stream()
                .map(o -> new WorkerOfferView(o.getId(), o.getStatus(), o.getOfferedAt(), o.getExpiresAt(),
                        o.getDistanceKm(), o.getScore(), jobs.get(o.getBookingId())))
                .toList();
    }
}
