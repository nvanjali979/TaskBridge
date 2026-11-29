package nl.taskbridge.assignment.application;

import java.time.Duration;

import nl.taskbridge.assignment.domain.ScoringWeights;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Assignment business rules (taskbridge.assignment.*).
 *
 * @param enabled            whether bookings are matched and offered to workers automatically. Off for now:
 *                           bookings stay REQUESTED and no offers are created. Switch on to use the engine.
 * @param offerTimeout       how long a worker has to respond to a standard job offer
 * @param urgentOfferTimeout how long a worker has to respond to an urgent job offer
 * @param travelBuffer       time blocked after the latest job end, for travelling to the next job
 * @param maxAttempts        offers made for one booking before it is marked UNASSIGNED
 * @param weights            scoring weights per strategy
 */
@ConfigurationProperties("taskbridge.assignment")
public record AssignmentProperties(Boolean enabled, Duration offerTimeout, Duration urgentOfferTimeout,
        Duration travelBuffer, Integer maxAttempts, Weights weights) {

    public record Weights(ScoringWeights standard, ScoringWeights urgent) {
    }

    public AssignmentProperties {
        enabled = enabled != null && enabled;
        offerTimeout = offerTimeout == null ? Duration.ofMinutes(15) : offerTimeout;
        urgentOfferTimeout = urgentOfferTimeout == null ? Duration.ofMinutes(2) : urgentOfferTimeout;
        travelBuffer = travelBuffer == null ? Duration.ofMinutes(30) : travelBuffer;
        maxAttempts = maxAttempts == null ? 5 : maxAttempts;
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("taskbridge.assignment.max-attempts must be at least 1");
        }
        if (weights == null || weights.standard() == null || weights.urgent() == null) {
            weights = new Weights(
                    weights != null && weights.standard() != null ? weights.standard()
                            : new ScoringWeights(0.35, 0.25, 0.20, 0.10, 0.10),
                    weights != null && weights.urgent() != null ? weights.urgent()
                            : new ScoringWeights(0.20, 0.30, 0.40, 0.05, 0.05));
        }
    }
}
