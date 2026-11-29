package nl.taskbridge.assignment.domain;

import java.time.LocalTime;
import java.util.UUID;

import nl.taskbridge.worker.domain.ExperienceLevel;

/** A worker who passed every hard filter for a booking, with the facts needed to score them. */
public record Candidate(
        UUID workerId,
        ExperienceLevel experienceLevel,
        boolean certified,
        double distanceKm,
        int maxTravelKm,
        int jobsThatDay,
        int maxDailyJobs,
        long ratingSum,
        int ratingCount,
        LocalTime workEnd) {
}
