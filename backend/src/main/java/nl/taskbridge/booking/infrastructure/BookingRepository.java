package nl.taskbridge.booking.infrastructure;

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

    @Query(value = "SELECT nextval('booking_reference_seq')", nativeQuery = true)
    long nextReferenceNumber();
}
