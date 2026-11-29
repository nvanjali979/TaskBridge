package nl.taskbridge.assignment.infrastructure;

import java.util.List;
import java.util.UUID;

import nl.taskbridge.assignment.domain.AssignmentOffer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentOfferRepository extends JpaRepository<AssignmentOffer, UUID> {

    List<AssignmentOffer> findByWorkerIdOrderByOfferedAtDesc(UUID workerId);

    List<AssignmentOffer> findByBookingIdOrderByAttemptNo(UUID bookingId);

    int countByBookingId(UUID bookingId);
}
