package nl.taskbridge.assignment.domain;

/**
 * Weights of the five matching factors. Configurable business rules, not universal values;
 * they must add up to 1 so the total score stays on a 0–100 scale.
 */
public record ScoringWeights(double skill, double availability, double distance, double rating, double workload) {

    public ScoringWeights {
        for (double w : new double[] {skill, availability, distance, rating, workload}) {
            if (w < 0) {
                throw new IllegalArgumentException("Scoring weights cannot be negative");
            }
        }
        double sum = skill + availability + distance + rating + workload;
        if (Math.abs(sum - 1.0) > 0.001) {
            throw new IllegalArgumentException("Scoring weights must add up to 1.0 but add up to " + sum);
        }
    }
}
