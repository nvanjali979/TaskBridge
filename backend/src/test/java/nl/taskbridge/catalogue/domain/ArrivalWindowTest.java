package nl.taskbridge.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class ArrivalWindowTest {

    @Test
    void convertsDutchWinterTimeToUtc() {
        ArrivalWindow window = new ArrivalWindow(LocalDate.of(2026, 12, 1), LocalTime.of(10, 0));
        assertThat(window.startInstant()).isEqualTo(Instant.parse("2026-12-01T09:00:00Z")); // CET = UTC+1
        assertThat(window.endInstant()).isEqualTo(Instant.parse("2026-12-01T11:00:00Z"));
    }

    @Test
    void convertsDutchSummerTimeToUtc() {
        ArrivalWindow window = new ArrivalWindow(LocalDate.of(2026, 7, 1), LocalTime.of(10, 0));
        assertThat(window.startInstant()).isEqualTo(Instant.parse("2026-07-01T08:00:00Z")); // CEST = UTC+2
    }

    @Test
    void rejectsUnsupportedStartTimes() {
        assertThatThrownBy(() -> new ArrivalWindow(LocalDate.of(2026, 12, 1), LocalTime.of(9, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void classifiesWeekendAndOutOfHours() {
        assertThat(new ArrivalWindow(LocalDate.of(2026, 12, 5), LocalTime.of(10, 0)).isWeekend()).isTrue();
        assertThat(new ArrivalWindow(LocalDate.of(2026, 12, 4), LocalTime.of(10, 0)).isWeekend()).isFalse();
        assertThat(new ArrivalWindow(LocalDate.of(2026, 12, 4), LocalTime.of(18, 0)).isOutOfHours()).isTrue();
        assertThat(new ArrivalWindow(LocalDate.of(2026, 12, 4), LocalTime.of(16, 0)).isOutOfHours()).isFalse();
    }
}
