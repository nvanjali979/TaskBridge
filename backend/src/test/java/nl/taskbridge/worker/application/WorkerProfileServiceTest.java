package nl.taskbridge.worker.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import nl.taskbridge.identity.domain.WorkerRegistered;
import nl.taskbridge.worker.domain.WorkerProfile;
import nl.taskbridge.worker.domain.WorkerStatus;
import nl.taskbridge.worker.infrastructure.WorkerProfileRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class WorkerProfileServiceTest {

    private final WorkerProfileRepository repository = mock(WorkerProfileRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneOffset.UTC);

    @Test
    void newWorkersAreActiveWhenVerificationIsOff() {
        assertThat(registeredStatus(false)).isEqualTo(WorkerStatus.ACTIVE);
    }

    @Test
    void newWorkersAwaitVerificationWhenItIsOn() {
        assertThat(registeredStatus(true)).isEqualTo(WorkerStatus.PENDING_VERIFICATION);
    }

    private WorkerStatus registeredStatus(boolean requireVerification) {
        new WorkerProfileService(repository, null, null, clock, requireVerification).on(new WorkerRegistered(UUID.randomUUID()));
        ArgumentCaptor<WorkerProfile> saved = ArgumentCaptor.forClass(WorkerProfile.class);
        verify(repository).save(saved.capture());
        return saved.getValue().getStatus();
    }
}
