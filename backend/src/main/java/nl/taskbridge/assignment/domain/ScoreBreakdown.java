package nl.taskbridge.assignment.domain;

/** Each factor on a 0–100 scale, and the weighted total. Stored with every offer for explainability. */
public record ScoreBreakdown(double skill, double availability, double distance, double rating, double workload,
        double total) {
}
