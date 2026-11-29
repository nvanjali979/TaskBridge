package nl.taskbridge.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class PriceCalculatorTest {

    // Plumbing: EUR 45 call-out + EUR 55/h for 90 minutes, 21% BTW.
    private static final ServiceCategory PLUMBING = new ServiceCategory("PLUMBING", "Plumbing",
            new BigDecimal("45.00"), new BigDecimal("55.00"), 90,
            new BigDecimal("1.50"), new BigDecimal("1.25"), new BigDecimal("1.20"), new BigDecimal("0.210"));

    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 1);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 12, 5);

    @Test
    void standardWeekdayPrice() {
        PriceEstimate estimate = PriceCalculator.estimate(PLUMBING, Urgency.STANDARD,
                new ArrivalWindow(TUESDAY, LocalTime.of(10, 0)));

        // 45 + 55 x 1.5 = 127.50 net; BTW 26.78; total 154.28
        assertThat(estimate.labour()).isEqualByComparingTo("82.50");
        assertThat(estimate.net()).isEqualByComparingTo("127.50");
        assertThat(estimate.vat()).isEqualByComparingTo("26.78");
        assertThat(estimate.total()).isEqualByComparingTo("154.28");
        assertThat(estimate.surcharges()).isEmpty();
        assertThat(estimate.durationMinutes()).isEqualTo(90);
    }

    @Test
    void rangeIsFifteenPercentRoundedOutwardsToWholeEuros() {
        PriceEstimate estimate = PriceCalculator.estimate(PLUMBING, Urgency.STANDARD,
                new ArrivalWindow(TUESDAY, LocalTime.of(10, 0)));

        // 154.28 x 0.85 = 131.14 -> 131; 154.28 x 1.15 = 177.42 -> 178
        assertThat(estimate.low()).isEqualByComparingTo("131.00");
        assertThat(estimate.high()).isEqualByComparingTo("178.00");
    }

    @Test
    void urgentJobsApplyUrgencyMultiplier() {
        PriceEstimate estimate = PriceCalculator.estimate(PLUMBING, Urgency.URGENT,
                new ArrivalWindow(TUESDAY, LocalTime.of(10, 0)));

        assertThat(estimate.net()).isEqualByComparingTo("191.25"); // 127.50 x 1.5
        assertThat(estimate.surcharges()).extracting(PriceEstimate.Surcharge::type).containsExactly("URGENT");
    }

    @Test
    void eveningWindowIsOutOfHours() {
        PriceEstimate estimate = PriceCalculator.estimate(PLUMBING, Urgency.STANDARD,
                new ArrivalWindow(TUESDAY, LocalTime.of(18, 0)));

        assertThat(estimate.net()).isEqualByComparingTo("159.38"); // 127.50 x 1.25
        assertThat(estimate.surcharges()).extracting(PriceEstimate.Surcharge::type).containsExactly("OUT_OF_HOURS");
    }

    @Test
    void weekendEveningUsesOnlyTheHigherTimingSurcharge() {
        PriceEstimate estimate = PriceCalculator.estimate(PLUMBING, Urgency.STANDARD,
                new ArrivalWindow(SATURDAY, LocalTime.of(18, 0)));

        // out-of-hours (1.25) beats weekend (1.20); they are not stacked
        assertThat(estimate.net()).isEqualByComparingTo("159.38");
        assertThat(estimate.surcharges()).extracting(PriceEstimate.Surcharge::type).containsExactly("OUT_OF_HOURS");
    }

    @Test
    void urgentWeekendStacksUrgencyAndTiming() {
        PriceEstimate estimate = PriceCalculator.estimate(PLUMBING, Urgency.URGENT,
                new ArrivalWindow(SATURDAY, LocalTime.of(10, 0)));

        assertThat(estimate.net()).isEqualByComparingTo("229.50"); // 127.50 x 1.5 x 1.2
        assertThat(estimate.surcharges()).extracting(PriceEstimate.Surcharge::type)
                .containsExactly("URGENT", "WEEKEND");
    }

    @Test
    void fromPriceIsTheLowEndOfTheStandardPrice() {
        assertThat(PriceCalculator.fromPrice(PLUMBING)).isEqualByComparingTo("131.00");
    }
}
