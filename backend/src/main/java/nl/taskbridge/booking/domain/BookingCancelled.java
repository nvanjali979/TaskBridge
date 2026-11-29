package nl.taskbridge.booking.domain;

import java.util.UUID;

/**
 * Published inside the cancellation transaction, just before the booking row is updated, so the
 * assignment module withdraws the open offer and releases reserved time atomically with the
 * cancellation, taking its locks in the same order as every other flow (offer first, then booking).
 */
public record BookingCancelled(UUID bookingId) {
}
