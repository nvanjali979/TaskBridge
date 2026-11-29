package nl.taskbridge.booking.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Booking lifecycle. Allowed transitions are defined here and nowhere else.
 *
 * <pre>
 * REQUESTED -> MATCHING -> OFFERED -> CONFIRMED -> IN_PROGRESS -> COMPLETED
 *                 ^           |
 *                 +-----------+  (decline / timeout)
 * MATCHING -> UNASSIGNED; most open states -> CANCELLED or EXPIRED
 * </pre>
 */
public enum BookingStatus {
    REQUESTED,
    MATCHING,
    OFFERED,
    CONFIRMED,
    IN_PROGRESS,
    COMPLETED,
    UNASSIGNED,
    CANCELLED,
    EXPIRED;

    public Set<BookingStatus> allowedNext() {
        return switch (this) {
            case REQUESTED -> EnumSet.of(MATCHING, CANCELLED, EXPIRED);
            case MATCHING -> EnumSet.of(OFFERED, UNASSIGNED, CANCELLED, EXPIRED);
            case OFFERED -> EnumSet.of(CONFIRMED, MATCHING, CANCELLED, EXPIRED);
            case CONFIRMED -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(COMPLETED);
            case UNASSIGNED -> EnumSet.of(MATCHING, OFFERED, CANCELLED, EXPIRED);
            case COMPLETED, CANCELLED, EXPIRED -> EnumSet.noneOf(BookingStatus.class);
        };
    }

    public boolean canTransitionTo(BookingStatus next) {
        return allowedNext().contains(next);
    }

    /** Customers may cancel any time before work has started. */
    public boolean isCancellableByCustomer() {
        return canTransitionTo(CANCELLED);
    }

    public boolean isTerminal() {
        return allowedNext().isEmpty();
    }
}
