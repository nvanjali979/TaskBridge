package nl.taskbridge.booking.domain;

import java.util.UUID;

/** Published when a customer creates a booking. The assignment module starts matching after commit. */
public record BookingRequested(UUID bookingId) {
}
