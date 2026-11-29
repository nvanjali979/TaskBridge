package nl.taskbridge.assignment.domain;

import java.util.UUID;

/**
 * An offer was declined or expired and the booking is MATCHING again.
 * The engine offers it to the next candidate once this transaction commits.
 */
public record OfferReleased(UUID bookingId) {
}
