package nl.taskbridge.booking.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import nl.taskbridge.booking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    List<Booking> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);

    Optional<Booking> findByIdAndCustomerId(UUID id, UUID customerId);

    Optional<Booking> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    @Query(value = """
            SELECT id FROM bookings
            WHERE status = 'REQUESTED' AND created_at < :createdBefore AND arrival_window_start > :now
            ORDER BY created_at
            LIMIT :limit
            """, nativeQuery = true)
    List<UUID> findWaitingForMatching(Instant createdBefore, Instant now, int limit);

    /** MATCHING without progress since {@code updatedBefore}: an attempt was interrupted mid-way. */
    @Query(value = """
            SELECT id FROM bookings
            WHERE status = 'MATCHING' AND updated_at < :updatedBefore AND arrival_window_start > :now
            ORDER BY updated_at
            LIMIT :limit
            """, nativeQuery = true)
    List<UUID> findStuckInMatching(Instant updatedBefore, Instant now, int limit);

    @Query(value = "SELECT nextval('booking_reference_seq')", nativeQuery = true)
    long nextReferenceNumber();
}
