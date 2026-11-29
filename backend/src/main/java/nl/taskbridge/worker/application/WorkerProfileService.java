package nl.taskbridge.worker.application;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import nl.taskbridge.identity.domain.WorkerRegistered;
import nl.taskbridge.worker.domain.WorkerProfile;
import nl.taskbridge.worker.infrastructure.WorkerProfileRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkerProfileService {

    private final WorkerProfileRepository profiles;
    private final Clock clock;

    WorkerProfileService(WorkerProfileRepository profiles, Clock clock) {
        this.profiles = profiles;
        this.clock = clock;
    }

    /** Runs inside the registration transaction: if this fails, the account is not created either. */
    @EventListener
    @Transactional
    public void on(WorkerRegistered event) {
        profiles.save(WorkerProfile.pendingVerification(event.userId(), clock.instant()));
    }

    @Transactional(readOnly = true)
    public Optional<WorkerProfile> find(UUID workerId) {
        return profiles.findById(workerId);
    }
}
