package nl.taskbridge.assignment.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import nl.taskbridge.assignment.domain.AssignmentOffer;
import nl.taskbridge.assignment.domain.OfferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AssignmentOfferRepository extends JpaRepository<AssignmentOffer, UUID> {

    List<AssignmentOffer> findByWorkerIdOrderByOfferedAtDesc(UUID workerId);

    List<AssignmentOffer> findByBookingIdOrderByAttemptNo(UUID bookingId);

    int countByBookingId(UUID bookingId);

    /** Locks the offer row so accept, decline, expiry and withdrawal never interleave. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM AssignmentOffer o WHERE o.id = :id")
    Optional<AssignmentOffer> findByIdForUpdate(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM AssignmentOffer o WHERE o.bookingId = :bookingId AND o.status = :status")
    Optional<AssignmentOffer> findByBookingIdAndStatusForUpdate(UUID bookingId, OfferStatus status);

    @Query(value = """
            SELECT id FROM assignment_offers
            WHERE status = 'OFFERED' AND expires_at <= :now
            ORDER BY expires_at
            LIMIT :limit
            """, nativeQuery = true)
    List<UUID> findDueForExpiry(Instant now, int limit);

    /**
     * Locks an open offer, skipping it if another transaction (a worker accepting right now, or another
     * sweeper instance) already holds the lock.
     */
    @Query(value = "SELECT * FROM assignment_offers WHERE id = :id AND status = 'OFFERED' FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    Optional<AssignmentOffer> lockOpenSkipLocked(UUID id);
}
