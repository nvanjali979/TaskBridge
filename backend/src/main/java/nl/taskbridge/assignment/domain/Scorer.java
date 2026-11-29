package nl.taskbridge.assignment.domain;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/**
 * Scores and ranks candidates. Pure functions, so the matching rules are easy to test and explain.
 *
 * <pre>
 * total = wS·S + wA·A + wD·D + wR·R + wW·W     (each factor 0–100)
 * S  skill:        JUNIOR 60, SKILLED 80, EXPERT 100; +10 if certified (max 100)
 * A  availability: 100 if the whole job fits in the worker's hours, 70 if only the arrival window does
 * D  distance:     100 × (1 − distance / max travel distance)
 * R  rating:       Bayesian average (prior 4.0 stars, weight 5 reviews) as a percentage of 5 stars
 * W  workload:     100 × (1 − jobs that day / max jobs per day)
 * </pre>
 */
public final class Scorer {

    static final double PRIOR_RATING = 4.0;
    static final int PRIOR_WEIGHT = 5;
    static final double PARTIAL_AVAILABILITY = 70;

    /** Best first; ties go to the closer worker, then the less busy one. */
    public static final Comparator<ScoredCandidate> RANKING = Comparator
            .comparingDouble((ScoredCandidate s) -> s.score().total()).reversed()
            .thenComparingDouble(s -> s.candidate().distanceKm())
            .thenComparingInt(s -> s.candidate().jobsThatDay())
            .thenComparing(s -> s.candidate().workerId());

    private Scorer() {
    }

    public record ScoredCandidate(Candidate candidate, ScoreBreakdown score) {
    }

    /**
     * @param latestJobEnd local time the job ends at the latest (end of arrival window + duration)
     */
    public static ScoreBreakdown score(Candidate c, ScoringWeights w, LocalTime latestJobEnd) {
        double skill = skillScore(c);
        double availability = !c.workEnd().isBefore(latestJobEnd) ? 100 : PARTIAL_AVAILABILITY;
        double distance = clamp(100 * (1 - c.distanceKm() / c.maxTravelKm()));
        double rating = ratingScore(c.ratingSum(), c.ratingCount());
        double workload = clamp(100 * (1 - (double) c.jobsThatDay() / c.maxDailyJobs()));
        double total = w.skill() * skill + w.availability() * availability + w.distance() * distance
                + w.rating() * rating + w.workload() * workload;
        return new ScoreBreakdown(round(skill), round(availability), round(distance), round(rating), round(workload),
                round(total));
    }

    public static List<ScoredCandidate> rank(List<Candidate> candidates, ScoringWeights weights, LocalTime latestJobEnd) {
        return candidates.stream()
                .map(c -> new ScoredCandidate(c, score(c, weights, latestJobEnd)))
                .sorted(RANKING)
                .toList();
    }

    static double skillScore(Candidate c) {
        double base = switch (c.experienceLevel()) {
            case JUNIOR -> 60;
            case SKILLED -> 80;
            case EXPERT -> 100;
        };
        return Math.min(100, base + (c.certified() ? 10 : 0));
    }

    static double ratingScore(long ratingSum, int ratingCount) {
        double average = (PRIOR_WEIGHT * PRIOR_RATING + ratingSum) / (PRIOR_WEIGHT + ratingCount);
        return clamp(average / 5 * 100);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(100, value));
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
