package nl.taskbridge.assignment.infrastructure;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Time blocked in a worker's diary. Uses SQL directly because the slot is a PostgreSQL
 * {@code tstzrange} protected by an exclusion constraint.
 */
@Repository
public class ReservationStore {

    private final JdbcClient jdbc;

    ReservationStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Holds the slot for the worker.
     *
     * @throws org.springframework.dao.DataIntegrityViolationException if it overlaps another active
     *         reservation of the same worker (exclusion constraint {@code no_overlapping_jobs})
     */
    public UUID hold(UUID workerId, UUID bookingId, Instant start, Instant end, Instant now) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO worker_reservations (id, worker_id, booking_id, slot, status, created_at, updated_at)
                VALUES (:id, :workerId, :bookingId, tstzrange(:start, :end, '[)'), 'HELD', :now, :now)
                """)
                .param("id", id)
                .param("workerId", workerId)
                .param("bookingId", bookingId)
                .param("start", utc(start))
                .param("end", utc(end))
                .param("now", utc(now))
                .update();
        return id;
    }

    /** Latest reservation status for this booking and worker, or null if none. */
    public String statusForBooking(UUID bookingId, UUID workerId) {
        return jdbc.sql("""
                SELECT status FROM worker_reservations
                WHERE booking_id = :bookingId AND worker_id = :workerId
                ORDER BY created_at DESC LIMIT 1
                """)
                .param("bookingId", bookingId)
                .param("workerId", workerId)
                .query(String.class)
                .optional()
                .orElse(null);
    }

    static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
