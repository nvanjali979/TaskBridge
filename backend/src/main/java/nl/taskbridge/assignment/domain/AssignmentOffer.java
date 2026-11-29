package nl.taskbridge.assignment.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A job offered to one worker, with the score that explains why they were chosen. */
@Entity
@Table(name = "assignment_offers")
public class AssignmentOffer {

    @Id
    private UUID id;

    @Column(name = "booking_id", nullable = false, updatable = false)
    private UUID bookingId;

    @Column(name = "worker_id", nullable = false, updatable = false)
    private UUID workerId;

    @Column(name = "attempt_no", nullable = false, updatable = false)
    private int attemptNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OfferStatus status;

    @Column(nullable = false, updatable = false)
    private String strategy;

    @Column(name = "score_total", nullable = false, updatable = false)
    private BigDecimal scoreTotal;

    @Column(name = "score_skill", nullable = false, updatable = false)
    private BigDecimal scoreSkill;

    @Column(name = "score_availability", nullable = false, updatable = false)
    private BigDecimal scoreAvailability;

    @Column(name = "score_distance", nullable = false, updatable = false)
    private BigDecimal scoreDistance;

    @Column(name = "score_rating", nullable = false, updatable = false)
    private BigDecimal scoreRating;

    @Column(name = "score_workload", nullable = false, updatable = false)
    private BigDecimal scoreWorkload;

    @Column(name = "distance_km", nullable = false, updatable = false)
    private BigDecimal distanceKm;

    @Column(name = "offered_at", nullable = false, updatable = false)
    private Instant offeredAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Version
    private Long version;

    protected AssignmentOffer() {
        // for JPA
    }

    public static AssignmentOffer create(UUID bookingId, UUID workerId, int attemptNo, String strategy,
            ScoreBreakdown score, double distanceKm, Instant now, Instant expiresAt) {
        AssignmentOffer o = new AssignmentOffer();
        o.id = UUID.randomUUID();
        o.bookingId = bookingId;
        o.workerId = workerId;
        o.attemptNo = attemptNo;
        o.status = OfferStatus.OFFERED;
        o.strategy = strategy;
        o.scoreTotal = decimal(score.total());
        o.scoreSkill = decimal(score.skill());
        o.scoreAvailability = decimal(score.availability());
        o.scoreDistance = decimal(score.distance());
        o.scoreRating = decimal(score.rating());
        o.scoreWorkload = decimal(score.workload());
        o.distanceKm = decimal(distanceKm);
        o.offeredAt = now;
        o.expiresAt = expiresAt;
        return o;
    }

    /** The worker accepted. */
    public void accept(Instant now) {
        close(OfferStatus.ACCEPTED, now);
    }

    /** The worker declined. */
    public void decline(Instant now) {
        close(OfferStatus.DECLINED, now);
    }

    /** The worker did not respond in time. */
    public void expire(Instant now) {
        close(OfferStatus.EXPIRED, now);
    }

    /** Taken back by the platform, e.g. because the customer cancelled. */
    public void withdraw(Instant now) {
        close(OfferStatus.WITHDRAWN, now);
    }

    public boolean isOpen() {
        return status == OfferStatus.OFFERED;
    }

    public boolean isPastExpiry(Instant now) {
        return !now.isBefore(expiresAt);
    }

    private void close(OfferStatus outcome, Instant now) {
        if (status != OfferStatus.OFFERED) {
            throw new OfferExceptions.OfferNotOpen(status);
        }
        status = outcome;
        respondedAt = now;
    }

    private static BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public UUID getWorkerId() {
        return workerId;
    }

    public int getAttemptNo() {
        return attemptNo;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public String getStrategy() {
        return strategy;
    }

    public ScoreBreakdown getScore() {
        return new ScoreBreakdown(scoreSkill.doubleValue(), scoreAvailability.doubleValue(),
                scoreDistance.doubleValue(), scoreRating.doubleValue(), scoreWorkload.doubleValue(),
                scoreTotal.doubleValue());
    }

    public BigDecimal getDistanceKm() {
        return distanceKm;
    }

    public Instant getOfferedAt() {
        return offeredAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }
}
