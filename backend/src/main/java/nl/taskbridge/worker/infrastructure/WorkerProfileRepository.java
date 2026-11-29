package nl.taskbridge.worker.infrastructure;

import java.util.UUID;

import nl.taskbridge.worker.domain.WorkerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkerProfileRepository extends JpaRepository<WorkerProfile, UUID> {
}
