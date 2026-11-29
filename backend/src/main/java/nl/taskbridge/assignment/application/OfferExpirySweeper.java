package nl.taskbridge.assignment.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import nl.taskbridge.assignment.infrastructure.AssignmentOfferRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expires offers nobody responded to in time, so the job moves on to the next professional.
 * Each offer is expired in its own transaction with {@code FOR UPDATE SKIP LOCKED}, which makes it safe
 * to run alongside workers responding and alongside other instances of the application.
 */
@Component
public class OfferExpirySweeper {

    private static final Logger log = LoggerFactory.getLogger(OfferExpirySweeper.class);
    private static final int BATCH_SIZE = 50;

    private final AssignmentOfferRepository offers;
    private final OfferResponseService responses;
    private final AssignmentProperties properties;
    private final Clock clock;

    OfferExpirySweeper(AssignmentOfferRepository offers, OfferResponseService responses,
            AssignmentProperties properties, Clock clock) {
        this.offers = offers;
        this.responses = responses;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${taskbridge.assignment.sweep-interval-ms:15000}",
            initialDelayString = "${taskbridge.assignment.sweep-interval-ms:15000}")
    void run() {
        if (!properties.enabled()) {
            return;
        }
        int expired = sweep();
        if (expired > 0) {
            log.info("Expired {} unanswered job offers", expired);
        }
    }

    /** @return how many offers were expired */
    public int sweep() {
        List<UUID> due = offers.findDueForExpiry(clock.instant(), BATCH_SIZE);
        int expired = 0;
        for (UUID offerId : due) {
            try {
                if (responses.expireIfDue(offerId)) {
                    expired++;
                }
            } catch (RuntimeException e) {
                log.error("Could not expire offer {}", offerId, e);
            }
        }
        return expired;
    }
}
