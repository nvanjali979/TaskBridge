package nl.taskbridge.assignment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import nl.taskbridge.worker.domain.ExperienceLevel;
import org.junit.jupiter.api.Test;

class ScorerTest {

    private static final ScoringWeights BEST_MATCH = new ScoringWeights(0.35, 0.25, 0.20, 0.10, 0.10);
    private static final LocalTime JOB_END = LocalTime.of(13, 30);

    private static Candidate candidate(ExperienceLevel level, double distanceKm, int jobsThatDay) {
        return new Candidate(UUID.randomUUID(), level, false, distanceKm, 20, jobsThatDay, 4, 0, 0,
                LocalTime.of(18, 0));
    }

    @Test
    void scoresEachFactor() {
        ScoreBreakdown score = Scorer.score(candidate(ExperienceLevel.SKILLED, 5, 1), BEST_MATCH, JOB_END);

        assertThat(score.skill()).isEqualTo(80);
        assertThat(score.availability()).isEqualTo(100);
        assertThat(score.distance()).isEqualTo(75); // 1 - 5/20
        assertThat(score.rating()).isEqualTo(80); // no reviews yet: prior of 4.0 stars
        assertThat(score.workload()).isEqualTo(75); // 1 - 1/4
        // 0.35*80 + 0.25*100 + 0.20*75 + 0.10*80 + 0.10*75 = 28 + 25 + 15 + 8 + 7.5
        assertThat(score.total()).isEqualTo(83.5);
    }

    @Test
    void certificationAddsTenToSkillCappedAtHundred() {
        Candidate junior = new Candidate(UUID.randomUUID(), ExperienceLevel.JUNIOR, true, 0, 10, 0, 4, 0, 0,
                LocalTime.MAX);
        Candidate expert = new Candidate(UUID.randomUUID(), ExperienceLevel.EXPERT, true, 0, 10, 0, 4, 0, 0,
                LocalTime.MAX);
        assertThat(Scorer.skillScore(junior)).isEqualTo(70);
        assertThat(Scorer.skillScore(expert)).isEqualTo(100);
    }

    @Test
    void partialAvailabilityWhenJobRunsPastWorkingHours() {
        Candidate earlyFinisher = new Candidate(UUID.randomUUID(), ExperienceLevel.SKILLED, false, 5, 20, 0, 4, 0, 0,
                LocalTime.of(12, 0));
        assertThat(Scorer.score(earlyFinisher, BEST_MATCH, JOB_END).availability()).isEqualTo(70);
    }

    @Test
    void bayesianRatingDoesNotOverrewardFewReviews() {
        double oneFiveStar = Scorer.ratingScore(5, 1);          // (20 + 5) / 6 = 4.17 stars
        double manyGoodReviews = Scorer.ratingScore(960, 200);  // (20 + 960) / 205 = 4.78 stars
        assertThat(manyGoodReviews).isGreaterThan(oneFiveStar);
        assertThat(oneFiveStar).isBetween(83.0, 84.0);
    }

    @Test
    void ranksByScoreThenDistanceThenWorkload() {
        Candidate nearSkilled = candidate(ExperienceLevel.SKILLED, 2, 0);
        Candidate farSkilled = candidate(ExperienceLevel.SKILLED, 10, 0);
        Candidate nearExpert = candidate(ExperienceLevel.EXPERT, 2, 0);

        List<Scorer.ScoredCandidate> ranked = Scorer.rank(List.of(farSkilled, nearSkilled, nearExpert), BEST_MATCH,
                JOB_END);

        assertThat(ranked).extracting(Scorer.ScoredCandidate::candidate)
                .containsExactly(nearExpert, nearSkilled, farSkilled);
    }

    @Test
    void equalScoresGoToTheCloserWorker() {
        // Distance weight 0 makes both scores equal; the tie-break must still prefer the closer worker.
        ScoringWeights skillOnly = new ScoringWeights(1, 0, 0, 0, 0);
        Candidate far = candidate(ExperienceLevel.SKILLED, 15, 0);
        Candidate near = candidate(ExperienceLevel.SKILLED, 3, 0);

        assertThat(Scorer.rank(List.of(far, near), skillOnly, JOB_END).getFirst().candidate()).isEqualTo(near);
    }

    @Test
    void nearestStrategyIsJustADifferentWeightSet() {
        ScoringWeights nearest = new ScoringWeights(0, 0, 1, 0, 0);
        Candidate nearJunior = candidate(ExperienceLevel.JUNIOR, 1, 0);
        Candidate farExpert = candidate(ExperienceLevel.EXPERT, 12, 0);

        assertThat(Scorer.rank(List.of(farExpert, nearJunior), nearest, JOB_END).getFirst().candidate())
                .isEqualTo(nearJunior);
    }

    @Test
    void weightsMustAddUpToOne() {
        assertThatThrownBy(() -> new ScoringWeights(0.5, 0.5, 0.5, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ScoringWeights(-0.1, 0.5, 0.6, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
