package nl.taskbridge.worker.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * A worker's professional profile. Shares its id with the worker's user account.
 * Skills, service area and working hours are added in MVP step 3.
 */
@Entity
@Table(name = "worker_profiles")
public class WorkerProfile {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkerStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private Long version;

    protected WorkerProfile() {
        // for JPA
    }

    public static WorkerProfile pendingVerification(UUID userId, Instant now) {
        WorkerProfile profile = new WorkerProfile();
        profile.userId = userId;
        profile.status = WorkerStatus.PENDING_VERIFICATION;
        profile.createdAt = now;
        return profile;
    }

    public UUID getUserId() {
        return userId;
    }

    public WorkerStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
