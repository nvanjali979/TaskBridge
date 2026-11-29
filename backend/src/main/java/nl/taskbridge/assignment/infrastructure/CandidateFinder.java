package nl.taskbridge.assignment.infrastructure;

import static nl.taskbridge.assignment.infrastructure.ReservationStore.utc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import nl.taskbridge.assignment.domain.Candidate;
import nl.taskbridge.worker.domain.ExperienceLevel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Applies every hard filter in one query, so only eligible workers are scored. A worker qualifies when:
 * <ul>
 *   <li>their account and profile are active and the profile has a base location;</li>
 *   <li>they have the skill (and a certification if the service requires one);</li>
 *   <li>their working hours that weekday cover the whole arrival window;</li>
 *   <li>the job is within their travel radius (great-circle distance);</li>
 *   <li>they have no active reservation overlapping the job slot;</li>
 *   <li>they have fewer active jobs that day than their daily maximum;</li>
 *   <li>they have not already been offered this booking.</li>
 * </ul>
 */
@Repository
public class CandidateFinder {

    private static final String SQL = """
            SELECT * FROM (
                SELECT wp.user_id                         AS worker_id,
                       ws.experience_level,
                       ws.certification_ref IS NOT NULL   AS certified,
                       wp.max_travel_km,
                       wp.max_daily_jobs,
                       wp.rating_sum,
                       wp.rating_count,
                       wh.end_time                        AS work_end,
                       6371 * 2 * asin(sqrt(
                           power(sin(radians(wp.base_latitude - :lat) / 2), 2)
                           + cos(radians(:lat)) * cos(radians(wp.base_latitude))
                             * power(sin(radians(wp.base_longitude - :lon) / 2), 2)
                       ))                                 AS distance_km,
                       (SELECT count(*) FROM worker_reservations r
                         WHERE r.worker_id = wp.user_id AND r.status IN ('HELD', 'CONFIRMED')
                           AND lower(r.slot) >= :dayStart AND lower(r.slot) < :dayEnd) AS jobs_that_day
                  FROM worker_profiles wp
                  JOIN users u          ON u.id = wp.user_id AND u.status = 'ACTIVE'
                  JOIN worker_skills ws ON ws.worker_id = wp.user_id AND ws.service_code = :serviceCode
                  JOIN working_hours wh ON wh.worker_id = wp.user_id AND wh.day_of_week = :dayOfWeek
                                       AND wh.start_time <= :windowStart AND wh.end_time >= :windowEnd
                 WHERE wp.status = 'ACTIVE'
                   AND wp.base_latitude IS NOT NULL
                   AND (:certificationRequired = false OR ws.certification_ref IS NOT NULL)
                   AND NOT EXISTS (SELECT 1 FROM worker_reservations r
                                    WHERE r.worker_id = wp.user_id AND r.status IN ('HELD', 'CONFIRMED')
                                      AND r.slot && tstzrange(:slotStart, :slotEnd, '[)'))
                   AND NOT EXISTS (SELECT 1 FROM assignment_offers o
                                    WHERE o.worker_id = wp.user_id AND o.booking_id = :bookingId)
            ) c
            WHERE c.distance_km <= c.max_travel_km
              AND c.jobs_that_day < c.max_daily_jobs
            """;

    private final JdbcClient jdbc;

    CandidateFinder(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Query(
            UUID bookingId,
            String serviceCode,
            boolean certificationRequired,
            double latitude,
            double longitude,
            LocalDate localDate,
            LocalTime localWindowStart,
            LocalTime localWindowEnd,
            Instant slotStart,
            Instant slotEnd,
            Instant dayStart,
            Instant dayEnd) {
    }

    public List<Candidate> find(Query q) {
        return jdbc.sql(SQL)
                .param("bookingId", q.bookingId())
                .param("serviceCode", q.serviceCode())
                .param("certificationRequired", q.certificationRequired())
                .param("lat", q.latitude())
                .param("lon", q.longitude())
                .param("dayOfWeek", q.localDate().getDayOfWeek().getValue())
                .param("windowStart", q.localWindowStart())
                .param("windowEnd", q.localWindowEnd())
                .param("slotStart", utc(q.slotStart()))
                .param("slotEnd", utc(q.slotEnd()))
                .param("dayStart", utc(q.dayStart()))
                .param("dayEnd", utc(q.dayEnd()))
                .query((rs, row) -> new Candidate(
                        rs.getObject("worker_id", UUID.class),
                        ExperienceLevel.valueOf(rs.getString("experience_level")),
                        rs.getBoolean("certified"),
                        rs.getDouble("distance_km"),
                        rs.getInt("max_travel_km"),
                        rs.getInt("jobs_that_day"),
                        rs.getInt("max_daily_jobs"),
                        rs.getLong("rating_sum"),
                        rs.getInt("rating_count"),
                        rs.getObject("work_end", LocalTime.class)))
                .list();
    }
}
